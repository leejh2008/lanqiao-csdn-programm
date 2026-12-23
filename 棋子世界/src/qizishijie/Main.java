package qizishijie;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.util.Enumeration;

import qizishijie.server.RoomManager;
import qizishijie.server.Server;
import qizishijie.server.Tunnel;

/**
 * 《棋子世界》启动入口：默认 8080，被占用时自动往后试到 8090。
 * 启动后自动建立公网隧道，并自动打开默认浏览器进入游戏首页。
 * 若检测到已有实例在运行，则直接打开已有页面，避免重复启动。
 * 参数：端口号；--no-tunnel 关闭自动隧道；--no-browser 不自动打开浏览器。
 */
public class Main {
    public static void main(String[] args) {
        int startPort = 8080;
        boolean autoTunnel = true;
        boolean autoBrowser = true;
        for (String a : args) {
            if ("--no-tunnel".equals(a)) { autoTunnel = false; continue; }
            if ("--no-browser".equals(a)) { autoBrowser = false; continue; }
            try { startPort = Integer.parseInt(a); } catch (Exception ignore) {}
        }
        if ("1".equals(System.getenv("QZ_NO_TUNNEL"))) autoTunnel = false;
        if ("1".equals(System.getenv("QZ_NO_BROWSER"))) autoBrowser = false;

        // 已有实例在运行：直接打开浏览器，不再重复启动
        for (int p = startPort; p <= startPort + 10; p++) {
            if (isOurServer(p)) {
                String url = "http://localhost:" + p;
                System.out.println("棋子世界已在运行：" + url);
                if (autoBrowser) openBrowser(url);
                return;
            }
        }

        RoomManager manager = new RoomManager();
        Server server = null;
        int port = startPort;
        for (; port <= startPort + 10; port++) {
            try {
                server = new Server(port, manager);
                break;
            } catch (Exception e) {
                server = null;
            }
        }
        if (server == null) {
            System.out.println("启动失败：端口 " + startPort + " - " + (startPort + 10) + " 都被占用。");
            return;
        }
        server.start();
        String lan = lanIp();
        if (lan != null) server.setLanBase("http://" + lan + ":" + port);
        System.out.println("==============================================");
        System.out.println("  棋子世界 已启动（Java 服务端）");
        System.out.println("  本机访问：http://localhost:" + port);
        if (lan != null) System.out.println("  局域网访问：http://" + lan + ":" + port);
        System.out.println("  对局说明：房主先手（五子棋黑 / 象棋红 / 国象白 / 围棋黑 / 跳棋黑）");
        System.out.println("  按 Ctrl+C 停止服务");
        System.out.println("==============================================");

        if (autoTunnel) {
            System.out.println("  正在自动建立公网隧道，通常 10-20 秒，请稍候…");
            final Tunnel tunnel = new Tunnel(port);
            server.setTunnel(tunnel);
            tunnel.startAsync();
            Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
                public void run() { tunnel.stop(); }
            }, "tunnel-shutdown"));
        } else {
            System.out.println("  已关闭自动公网隧道（--no-tunnel）");
        }

        if (autoBrowser) {
            final String url = "http://localhost:" + port;
            Thread t = new Thread(new Runnable() {
                public void run() {
                    try { Thread.sleep(500); } catch (InterruptedException ignore) {}
                    openBrowser(url);
                }
            }, "open-browser");
            t.setDaemon(true);
            t.start();
        }
    }

    /** 探测某端口是否已经是《棋子世界》服务。 */
    private static boolean isOurServer(int port) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/api/health").openConnection();
            c.setConnectTimeout(350);
            c.setReadTimeout(500);
            int code = c.getResponseCode();
            if (code != 200) return false;
            BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            String body = sb.toString();
            return body.contains("\"ok\":true") && body.contains("\"port\":" + port);
        } catch (Exception e) {
            return false;
        }
    }

    private static void openBrowser(String url) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            ProcessBuilder pb;
            if (os.contains("win")) pb = new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url);
            else if (os.contains("mac")) pb = new ProcessBuilder("open", url);
            else pb = new ProcessBuilder("xdg-open", url);
            pb.redirectErrorStream(true);
            pb.start();
        } catch (Exception e) {
            System.out.println("  未能自动打开浏览器，请手动访问：" + url);
        }
    }

    private static String lanIp() {
        try {
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            while (nis.hasMoreElements()) {
                NetworkInterface ni = nis.nextElement();
                if (ni.isLoopback() || !ni.isUp() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
                }
            }
        } catch (Exception ignore) {}
        return null;
    }
}
