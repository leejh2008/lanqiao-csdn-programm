package qizishijie.server;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 启动时自动建立公网隧道，按顺序尝试多个免费服务，谁先成功用谁：
 *   0. tunnelmole（本地 Node 客户端，WebSocket 隧道，速度较快、无提示页；需项目 tools/tunnelmole）
 *   1. cloudflared 快速隧道（HTTPS、无提示页，但共享网络下可能被 Cloudflare 限流 429）
 *   2. pinggy.io（SSH 反向隧道，首次打开需点一次 Enter site，约 60 分钟后自动重连）
 *   3. localhost.run（SSH 反向隧道，兜底）
 * 全程后台线程执行，不阻塞主服务；状态通过 getters 暴露给 /api/health。
 */
public class Tunnel {
    private static final Pattern[] TUNNELMOLE_PATTERNS = {
        Pattern.compile("https://[a-zA-Z0-9-]+\\.tunnelmole\\.net")
    };
    private static final Pattern[] CF_PATTERNS = {
        Pattern.compile("https://(?!api\\.)[a-zA-Z0-9-]+\\.trycloudflare\\.com")
    };
    private static final Pattern[] PINGGY_PATTERNS = {
        Pattern.compile("https://[a-zA-Z0-9-]+\\.free\\.pinggy\\.net"),
        Pattern.compile("https://[a-zA-Z0-9-]+\\.run\\.pinggy-free\\.link")
    };
    private static final Pattern[] LHR_PATTERNS = {
        Pattern.compile("https://[a-zA-Z0-9-]+\\.(?:app\\.)?lhr\\.life")
    };

    private volatile String status = "starting"; // starting | running | failed
    private volatile String url = null;
    private volatile String provider = null;
    private volatile String note = "";
    private volatile String message = "正在建立公网隧道…";
    private volatile int attempts = 0;
    private volatile Process process;
    private volatile boolean stopped = false;
    private final int port;

    public Tunnel(int port) { this.port = port; }

    public void startAsync() {
        Thread t = new Thread(new Runnable() { public void run() { Tunnel.this.run(); } }, "tunnel");
        t.setDaemon(true);
        t.start();
    }

    private void run() {
        String target = "http://127.0.0.1:" + port;
        String cf = findCloudflared();
        String ssh = findSsh();

        // 0) tunnelmole：速度较快，无提示页，先试
        String node = findNode();
        String tm = findTunnelmoleClient();
        if (node != null && tm != null && !stopped) {
            List<String> cmd = Arrays.asList(node, tm, String.valueOf(port));
            int fails = 0;
            while (!stopped && fails < 3) {
                attempts++;
                message = "正在建立公网隧道（第 " + attempts + " 次尝试，tunnelmole）…";
                Session s = open(cmd, TUNNELMOLE_PATTERNS, 22000, "tunnelmole");
                if (s == null) { fails++; sleep(2000); continue; }
                fails = 0;
                publish(s.url, "tunnelmole", "免费加密隧道，无额外提示页", "公网隧道已连通（tunnelmole）");
                s.awaitExit();
                if (stopped) return;
                url = null; status = "starting"; message = "tunnelmole 隧道已断开，正在自动重连…";
                sleep(1500);
            }
        }

        // 1) cloudflared：快速、无提示页，先试两次
        if (cf != null) {
            for (int i = 1; i <= 3 && !stopped; i++) {
                attempts++;
                message = "正在建立公网隧道（第 " + attempts + " 次尝试）…";
                List<String> cmd = Arrays.asList(cf, "tunnel", "--url", target, "--no-autoupdate");
                Session s = open(cmd, CF_PATTERNS, 22000, "cloudflared");
                if (s != null) {
                    publish(s.url, "cloudflared", "Cloudflare 加密隧道，无额外提示页", "公网隧道已连通");
                    s.awaitExit();
                    if (stopped) return;
                    url = null; status = "starting"; message = "隧道连接中断，正在自动重连…";
                    sleep(1500);
                } else {
                    sleep(2500);
                }
            }
        }

        // 2) pinggy：首次连接最多试 3 次；连上后断线自动重连
        if (ssh != null && !stopped) {
            List<String> cmd = Arrays.asList(ssh, "-4", "-T", "-p", "443",
                    "-o", "StrictHostKeyChecking=no", "-o", "UserKnownHostsFile=/dev/null",
                    "-o", "BatchMode=yes", "-o", "ServerAliveInterval=30", "-o", "ServerAliveCountMax=3",
                    "-o", "ConnectTimeout=15", "-o", "LogLevel=ERROR",
                    "-R0:localhost:" + port, "a.pinggy.io");
            int fails = 0;
            while (!stopped && fails < 3) {
                attempts++;
                message = "正在建立公网隧道（第 " + attempts + " 次尝试，pinggy）…";
                Session s = open(cmd, PINGGY_PATTERNS, 22000, "pinggy");
                if (s == null) { fails++; sleep(3000); continue; }
                fails = 0;
                publish(s.url, "pinggy", "首次打开需点一次 Enter site；免费隧道约 60 分钟后自动重连并更换网址", "公网隧道已连通（pinggy）");
                s.awaitExit();
                if (stopped) return;
                url = null; status = "starting"; message = "pinggy 隧道已断开，正在自动重连…";
                sleep(1500);
            }
        }

        // 3) localhost.run：最后兜底
        if (ssh != null && !stopped) {
            List<String> cmd = Arrays.asList(ssh, "-T",
                    "-o", "StrictHostKeyChecking=no", "-o", "UserKnownHostsFile=/dev/null",
                    "-o", "BatchMode=yes", "-o", "ServerAliveInterval=30", "-o", "ConnectTimeout=15",
                    "-o", "LogLevel=ERROR", "-R", "80:localhost:" + port, "nokey@localhost.run");
            for (int i = 1; i <= 3 && !stopped; i++) {
                attempts++;
                message = "正在建立公网隧道（第 " + attempts + " 次尝试，localhost.run）…";
                Session s = open(cmd, LHR_PATTERNS, 25000, "localhost.run");
                if (s != null) {
                    publish(s.url, "localhost.run", "免费隧道，速度较慢，仅作备用", "公网隧道已连通（localhost.run）");
                    s.awaitExit();
                    if (stopped) return;
                    url = null; status = "starting"; message = "localhost.run 隧道已断开，正在自动重连…";
                    sleep(1500);
                } else {
                    sleep(2500);
                }
            }
        }

        if (!stopped) {
            status = "failed";
            message = "公网隧道自动建立失败，可稍后重启程序重试；同一 WiFi 下仍可用局域网地址";
            System.out.println("  [隧道] 自动建立失败，同一 WiFi 下仍可用局域网地址");
        }
    }

    private void publish(String gotUrl, String prov, String tip, String msg) {
        url = gotUrl;
        provider = prov;
        note = tip;
        status = "running";
        message = msg;
        System.out.println("  公网地址：" + gotUrl + "   （" + prov + "）");
        if (!tip.isEmpty()) System.out.println("  说明：" + tip);
        System.out.println("  提示：网址每次重启都会变，以本窗口显示的为准");
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { /* ignore */ }
    }

    private static class Session {
        Process proc;
        BlockingQueue<String> lines;
        volatile boolean connected = false;
        String url;

        void awaitExit() {
            while (proc.isAlive()) {
                try {
                    String line = lines.poll(1000, TimeUnit.MILLISECONDS);
                    if ("__EOF__".equals(line)) return;
                } catch (InterruptedException e) { return; }
            }
        }
    }

    /** 启动进程并等待输出中出现隧道地址；失败返回 null（进程已清理）。 */
    private Session open(List<String> cmd, Pattern[] patterns, long timeoutMs, String label) {
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            p = pb.start();
            process = p;
            final Session s = new Session();
            s.proc = p;
            s.lines = new LinkedBlockingQueue<String>();
            final Process fp = p;
            Thread reader = new Thread(new Runnable() {
                public void run() {
                    try {
                        BufferedReader br = new BufferedReader(new InputStreamReader(fp.getInputStream(), "UTF-8"));
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (!s.connected) s.lines.offer(line);
                        }
                    } catch (Exception ignore) {}
                    s.lines.offer("__EOF__");
                }
            }, "tunnel-reader");
            reader.setDaemon(true);
            reader.start();

            long deadline = System.currentTimeMillis() + timeoutMs;
            String lastErr = null;
            while (System.currentTimeMillis() < deadline && !stopped) {
                String line = s.lines.poll(300, TimeUnit.MILLISECONDS);
                if (line == null) { if (!p.isAlive()) break; continue; }
                if ("__EOF__".equals(line)) break;
                for (Pattern pat : patterns) {
                    Matcher m = pat.matcher(line);
                    if (m.find()) {
                        s.url = m.group();
                        s.connected = true;
                        return s;
                    }
                }
                String low = line.toLowerCase();
                if (low.contains("err") || low.contains("429") || low.contains("failed") || low.contains("error")
                        || low.contains("denied") || low.contains("refused")) {
                    lastErr = line;
                }
            }
            if (lastErr != null) System.out.println("  [隧道] " + label + "：" + lastErr.trim());
        } catch (Exception e) {
            System.out.println("  [隧道] 启动 " + label + " 失败：" + e.getMessage());
        } finally {
            if (p != null && !p.isAlive()) { try { p.destroy(); } catch (Exception ignore) {} }
        }
        if (p != null) {
            try { p.destroy(); } catch (Exception ignore) {}
        }
        process = null;
        return null;
    }

    public void stop() {
        stopped = true;
        Process p = process;
        if (p != null) { try { p.destroy(); } catch (Exception ignore) {} }
    }

    public String getUrl() { return url; }
    public String getStatus() { return status; }
    public String getProvider() { return provider; }
    public String getNote() { return note; }
    public String getMessage() { return message; }
    public int getAttempts() { return attempts; }

    /** 依次查找：环境变量、常见安装路径、PATH。 */
    public static String findCloudflared() {
        String env = System.getenv("QZ_CLOUDFLARED");
        if (env != null && new File(env).isFile()) return env;
        String[] candidates = {
            "C:\\Program Files (x86)\\cloudflared\\cloudflared.exe",
            "C:\\Program Files\\cloudflared\\cloudflared.exe",
            "C:\\cloudflared\\cloudflared.exe",
            "/usr/local/bin/cloudflared",
            "/opt/homebrew/bin/cloudflared",
            "/usr/bin/cloudflared"
        };
        for (String c : candidates) if (new File(c).isFile()) return c;
        return fromPath("cloudflared");
    }

    /** 查找 node：环境变量、常见安装路径、PATH。 */
    public static String findNode() {
        String env = System.getenv("QZ_NODE");
        if (env != null && new File(env).isFile()) return env;
        String[] candidates = {
            "C:\\Program Files\\nodejs\\node.exe",
            "C:\\Program Files (x86)\\nodejs\\node.exe"
        };
        for (String c : candidates) if (new File(c).isFile()) return c;
        return fromPath("node");
    }

    /** 查找 tunnelmole 客户端脚本：环境变量、jar/工作目录下的 tools/tunnelmole、PATH。 */
    public static String findTunnelmoleClient() {
        String env = System.getenv("QZ_TUNNELMOLE");
        if (env != null && new File(env).isFile()) return env;
        String rel = "tools/tunnelmole/node_modules/tunnelmole/dist/bin/tunnelmole.js";
        List<String> bases = new ArrayList<String>();
        try {
            File code = new File(Tunnel.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File dir = code.isFile() ? code.getParentFile() : code;
            if (dir != null) bases.add(dir.getAbsolutePath());
        } catch (Exception ignore) {}
        bases.add(System.getProperty("user.dir", "."));
        for (String b : bases) {
            File f = new File(b, rel);
            if (f.isFile()) return f.getAbsolutePath();
        }
        return null;
    }

    /** 查找 ssh：Windows 自带 OpenSSH、常见路径、PATH。 */
    public static String findSsh() {
        String env = System.getenv("QZ_SSH");
        if (env != null && new File(env).isFile()) return env;
        String[] candidates = {
            "C:\\Windows\\System32\\OpenSSH\\ssh.exe",
            "/usr/bin/ssh",
            "/usr/local/bin/ssh",
            "/opt/homebrew/bin/ssh"
        };
        for (String c : candidates) if (new File(c).isFile()) return c;
        return fromPath("ssh");
    }

    private static String fromPath(String name) {
        boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
        try {
            Process p = new ProcessBuilder(win ? "where" : "which", name).redirectErrorStream(true).start();
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = br.readLine();
            p.waitFor();
            if (line != null) {
                line = line.trim();
                if (!line.isEmpty() && new File(line).isFile()) return line;
            }
        } catch (Exception ignore) {}
        return null;
    }
}
