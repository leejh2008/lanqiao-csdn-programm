package qizishijie.server;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import qizishijie.core.Game;
import qizishijie.core.GameException;
import qizishijie.core.Games;
import qizishijie.core.Json;

/** HTTP 服务：静态页面 + JSON 接口 + SSE 实时推送。 */
public class Server {
    private final RoomManager manager;
    private final HttpServer server;
    private final int port;
    private final File webDir;
    private volatile Tunnel tunnel;
    private volatile String lanBase = "";

    public Server(int port, RoomManager manager) throws IOException {
        this.manager = manager;
        this.port = port;
        String dir = System.getProperty("qizishijie.web", "web");
        this.webDir = new File(dir);
        this.server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        this.server.createContext("/api/", new ApiHandler());
        this.server.createContext("/", new StaticHandler());
        this.server.setExecutor(Executors.newCachedThreadPool());
    }

    public int getPort() { return port; }

    public void setTunnel(Tunnel tunnel) { this.tunnel = tunnel; }

    public void setLanBase(String lanBase) { this.lanBase = lanBase == null ? "" : lanBase; }

    public void start() { server.start(); }

    // ================= API =================
    private class ApiHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            try {
                String path = ex.getRequestURI().getPath();
                String method = ex.getRequestMethod();
                String[] seg = path.split("/");
                // /api/rooms, /api/local, /api/health
                if ("GET".equals(method) && "/api/health".equals(path)) {
                    Map<String, Object> res = new LinkedHashMap<String, Object>();
                    res.put("ok", true);
                    res.put("port", port);
                    res.put("lanUrl", lanBase);
                    Tunnel t = tunnel;
                    if (t != null) {
                        Map<String, Object> tm = new LinkedHashMap<String, Object>();
                        tm.put("status", t.getStatus());
                        tm.put("url", t.getUrl() == null ? "" : t.getUrl());
                        tm.put("provider", t.getProvider() == null ? "" : t.getProvider());
                        tm.put("note", t.getNote() == null ? "" : t.getNote());
                        tm.put("message", t.getMessage());
                        tm.put("attempts", t.getAttempts());
                        res.put("tunnel", tm);
                    }
                    sendJson(ex, 200, Json.stringify(res));
                    return;
                }
                if ("POST".equals(method) && "/api/rooms".equals(path)) {
                    Map<String, Object> body = readBody(ex);
                    Room r = manager.createOnline(Json.str(body.get("game"), ""), Json.str(body.get("name"), ""), Json.num(body.get("minutes"), 0));
                    Map<String, Object> res = new LinkedHashMap<String, Object>();
                    res.put("ok", true);
                    res.put("code", r.code);
                    res.put("token", r.host.token);
                    res.put("role", "host");
                    res.put("color", r.host.color);
                    res.put("game", r.gameId);
                    sendJson(ex, 200, Json.stringify(res));
                    return;
                }
                if ("POST".equals(method) && "/api/local".equals(path)) {
                    Map<String, Object> body = readBody(ex);
                    Room r = manager.createLocal(Json.str(body.get("game"), ""), Json.str(body.get("mode"), "local"),
                            Json.str(body.get("name"), "玩家"), Json.str(body.get("difficulty"), "normal"),
                            Json.str(body.get("color"), ""), Json.num(body.get("minutes"), 0));
                    Map<String, Object> res = new LinkedHashMap<String, Object>();
                    res.put("ok", true);
                    res.put("code", r.code);
                    res.put("token", r.host.token);
                    res.put("role", "host");
                    res.put("color", r.host.color);
                    res.put("game", r.gameId);
                    res.put("mode", r.mode);
                    sendJson(ex, 200, Json.stringify(res));
                    return;
                }
                if (seg.length >= 4 && "api".equals(seg[1]) && "rooms".equals(seg[2])) {
                    String code = seg[3];
                    if ("GET".equals(method) && seg.length == 5 && "events".equals(seg[4])) {
                        handleSse(ex, code);
                        return;
                    }
                    if ("GET".equals(method) && seg.length == 5 && "poll".equals(seg[4])) {
                        Map<String, String> q = query(ex);
                        Room r = manager.get(code);
                        Room.Seat seat = r == null ? null : r.seatByToken(q.get("token"));
                        if (seat == null) { sendJson(ex, 403, "{\"ok\":false,\"error\":\"房间不存在或身份失效\"}"); return; }
                        long since = parseLong(q.get("since"), 0);
                        long timeout = Math.min(20000L, Math.max(1000L, parseLong(q.get("timeout"), 12000L)));
                        String snap = manager.longPoll(r, seat, since, timeout);
                        sendJson(ex, 200, snap);
                        return;
                    }
                    if ("GET".equals(method) && seg.length == 5 && "info".equals(seg[4])) {
                        Room r = manager.get(code);
                        if (r == null) throw new GameException("房间不存在");
                        sendJson(ex, 200, manager.publicInfo(r));
                        return;
                    }
                    if ("GET".equals(method) && seg.length == 4) {
                        Map<String, String> q = query(ex);
                        Room r = manager.get(code);
                        Room.Seat seat = r == null ? null : r.seatByToken(q.get("token"));
                        if (seat == null) { sendJson(ex, 403, "{\"ok\":false,\"error\":\"房间不存在或身份失效\"}"); return; }
                        sendJson(ex, 200, manager.snapshot(r));
                        return;
                    }
                    if ("POST".equals(method) && seg.length == 5 && "join".equals(seg[4])) {
                        Map<String, Object> body = readBody(ex);
                        Room.Seat guest = manager.join(code, Json.str(body.get("name"), ""));
                        Map<String, Object> res = new LinkedHashMap<String, Object>();
                        res.put("ok", true);
                        res.put("code", code.toUpperCase());
                        res.put("token", guest.token);
                        res.put("role", "guest");
                        res.put("color", guest.color);
                        sendJson(ex, 200, Json.stringify(res));
                        return;
                    }
                    if ("POST".equals(method) && seg.length == 5 && "action".equals(seg[4])) {
                        Map<String, Object> body = readBody(ex);
                        Room r = manager.get(code);
                        if (r == null) throw new GameException("房间不存在");
                        String token = Json.str(body.get("token"), "");
                        Map<String, Object> action = Json.asMap(body.get("action"));
                        manager.handleAction(r, token, action);
                        sendJson(ex, 200, "{\"ok\":true}");
                        return;
                    }
                }
                sendJson(ex, 404, "{\"ok\":false,\"error\":\"接口不存在\"}");
            } catch (GameException e) {
                sendJson(ex, 200, Json.stringify(errMap(e.getMessage())));
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(ex, 500, Json.stringify(errMap("服务器内部错误")));
            }
        }
    }

    private static long parseLong(String s, long def) {
        if (s == null) return def;
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return def; }
    }

    private static Map<String, Object> errMap(String msg) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("ok", false);
        m.put("error", msg == null ? "操作失败" : msg);
        return m;
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes("UTF-8");
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "application/json; charset=utf-8");
        h.set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        OutputStream os = ex.getResponseBody();
        os.write(bytes);
        os.close();
    }

    private static Map<String, Object> readBody(HttpExchange ex) throws IOException {
        InputStream in = ex.getRequestBody();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        String text = new String(bo.toByteArray(), "UTF-8").trim();
        if (text.isEmpty()) return new LinkedHashMap<String, Object>();
        Object v = Json.parse(text);
        return Json.asMap(v);
    }

    private static Map<String, String> query(HttpExchange ex) {
        Map<String, String> map = new HashMap<String, String>();
        String q = ex.getRequestURI().getRawQuery();
        if (q == null) return map;
        for (String pair : q.split("&")) {
            int i = pair.indexOf('=');
            try {
                if (i < 0) map.put(URLDecoder.decode(pair, "UTF-8"), "");
                else map.put(URLDecoder.decode(pair.substring(0, i), "UTF-8"), URLDecoder.decode(pair.substring(i + 1), "UTF-8"));
            } catch (Exception ignore) {}
        }
        return map;
    }

    private void handleSse(HttpExchange ex, String code) throws IOException {
        Map<String, String> q = query(ex);
        Room r = manager.get(code);
        Room.Seat seat = r == null ? null : r.seatByToken(q.get("token"));
        if (seat == null) {
            sendJson(ex, 403, "{\"ok\":false,\"error\":\"房间不存在或身份失效\"}");
            return;
        }
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "text/event-stream; charset=utf-8");
        h.set("Cache-Control", "no-cache, no-transform");
        h.set("Connection", "keep-alive");
        h.set("X-Accel-Buffering", "no");
        ex.sendResponseHeaders(200, 0);
        OutputStream os = ex.getResponseBody();
        SseClient client = new SseClient();
        manager.connect(r, seat, client);
        try {
            while (true) {
                String msg = client.queue.poll(15, TimeUnit.SECONDS);
                if (msg == null) {
                    os.write(": ping\n\n".getBytes("UTF-8"));
                    os.flush();
                } else {
                    os.write(msg.getBytes("UTF-8"));
                    os.flush();
                }
            }
        } catch (Exception e) {
            // 客户端断开
        } finally {
            manager.disconnect(r, seat, client);
            try { os.close(); } catch (Exception ignore) {}
            ex.close();
        }
    }

    // ================= 静态资源 =================
    private class StaticHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String path = ex.getRequestURI().getPath();
            if (path.equals("/")) path = "/index.html";
            if (path.contains("..")) { send404(ex); return; }
            byte[] data = null;
            File f = new File(webDir, path);
            if (f.isFile()) {
                data = readFile(f);
            } else {
                InputStream in = Server.class.getResourceAsStream("/web" + path);
                if (in != null) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    in.close();
                    data = bo.toByteArray();
                }
            }
            if (data == null) { send404(ex); return; }
            Headers h = ex.getResponseHeaders();
            h.set("Content-Type", mime(path));
            h.set("Cache-Control", "no-cache");
            ex.sendResponseHeaders(200, data.length);
            OutputStream os = ex.getResponseBody();
            os.write(data);
            os.close();
        }
    }

    private static byte[] readFile(File f) throws IOException {
        FileInputStream in = new FileInputStream(f);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toByteArray();
    }

    private static void send404(HttpExchange ex) throws IOException {
        byte[] b = "Not Found".getBytes("UTF-8");
        ex.sendResponseHeaders(404, b.length);
        OutputStream os = ex.getResponseBody();
        os.write(b);
        os.close();
    }

    private static String mime(String path) {
        String p = path.toLowerCase();
        if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html; charset=utf-8";
        if (p.endsWith(".css")) return "text/css; charset=utf-8";
        if (p.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (p.endsWith(".json")) return "application/json; charset=utf-8";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".ico")) return "image/x-icon";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".txt") || p.endsWith(".md")) return "text/plain; charset=utf-8";
        return "application/octet-stream";
    }
}
