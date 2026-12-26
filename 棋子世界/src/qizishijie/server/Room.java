package qizishijie.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;

import qizishijie.core.Clock;
import qizishijie.core.Game;
import qizishijie.core.Json;

/** 一个对局房间（联网 / 同屏双人 / 人机共用）。 */
public class Room {
    public static class Seat {
        public String role;   // host / guest
        public String token;
        public String name;
        public String color;
        public volatile boolean connected = false;
        public volatile long lastSeen = 0;
        public volatile SseClient sse;
    }

    public String code;
    public String mode;      // online | local | ai
    public String gameId;
    public Game game;

    public Seat host;
    public Seat guest;

    public Object state;
    public final List<Object> history = new ArrayList<Object>();
    public final List<String> labels = new ArrayList<String>();
    /** 已被吃掉的棋子：{color, piece, ply, x, y}，ply 为该步序号（从 1 开始，对应棋谱条数）。 */
    public final List<Map<String, Object>> captures = new ArrayList<Map<String, Object>>();
    /** 与 history / labels 平行：每一手吃掉了几个棋子，悔棋时按此回退 captures。 */
    public final List<Integer> capCounts = new ArrayList<Integer>();
    public Clock clock;
    public long mainMs = 0; // 发起人选择的总时长（毫秒），0 表示棋种默认

    public String status = "waiting"; // waiting | playing | over

    public String pendingType = null; // hint | undo | draw | restart
    public String pendingBy = null;
    public int pendingSeq = 0;

    public Map<String, Object> hint = null;
    public long hintSeq = 0;

    public Map<String, Object> notice = null;
    public long noticeSeq = 0;

    // 对局内聊天（最近 40 条）与互动限频
    public final List<Map<String, Object>> chat = new ArrayList<Map<String, Object>>();
    public int chatSeq = 0;
    public long lastChatAt = 0;
    public long lastUrgeAt = 0;

    public int seq = 0;
    public long version = 0;
    public String aiColor = null;
    public String aiLevel = null;
    public boolean aiThinking = false;

    public long createdAt = System.currentTimeMillis();
    public long lastActivity = System.currentTimeMillis();
    public ScheduledFuture<?> timerFuture;

    public Seat seatOf(String role) {
        if ("host".equals(role)) return host;
        if ("guest".equals(role)) return guest;
        return null;
    }

    public Seat seatByToken(String token) {
        if (token == null) return null;
        if (host != null && token.equals(host.token)) return host;
        if (guest != null && token.equals(guest.token)) return guest;
        return null;
    }

    public Seat seatByColor(String color) {
        if (host != null && color.equals(host.color)) return host;
        if (guest != null && color.equals(guest.color)) return guest;
        return null;
    }

    public Seat opponent(Seat seat) {
        if (seat == null) return null;
        if ("host".equals(seat.role)) return guest;
        return host;
    }

    private Map<String, Object> seatJson(Seat s) {
        if (s == null) return null;
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("role", s.role);
        m.put("name", s.name);
        m.put("color", s.color);
        m.put("connected", s.connected);
        return m;
    }

    private boolean needsLegal() {
        return "xiangqi".equals(gameId) || "chess".equals(gameId) || "draughts".equals(gameId)
                || "doushouqi".equals(gameId) || "cncheckers".equals(gameId)
                || "junqi".equals(gameId) || "ninemens".equals(gameId) || "feixingqi".equals(gameId);
    }

    /** 生成完整房间快照（JSON 字符串），每次调用 seq 自增。 */
    public synchronized String buildSnapshot() {
        seq++;
        long now = System.currentTimeMillis();
        Map<String, Object> snap = new LinkedHashMap<String, Object>();
        snap.put("code", code);
        snap.put("mode", mode);
        snap.put("game", gameId);
        snap.put("status", status);
        snap.put("seq", seq);
        snap.put("version", version);
        snap.put("host", seatJson(host));
        snap.put("guest", seatJson(guest));
        snap.put("state", Json.raw(game.stateJson(state)));
        snap.put("clock", Json.raw(clock.toJson(now)));
        if (needsLegal() && "playing".equals(status)) snap.put("legal", game.legalMoves(state));
        snap.put("labels", new ArrayList<String>(labels));
        snap.put("captures", new ArrayList<Map<String, Object>>(captures));
        snap.put("ply", labels.size());
        if (pendingType == null) snap.put("pending", null);
        else {
            Map<String, Object> p = new LinkedHashMap<String, Object>();
            p.put("id", pendingSeq);
            p.put("type", pendingType);
            p.put("by", pendingBy);
            snap.put("pending", p);
        }
        snap.put("hint", hint);
        if ("ai".equals(mode)) {
            Map<String, Object> ai = new LinkedHashMap<String, Object>();
            ai.put("color", aiColor);
            ai.put("level", aiLevel);
            ai.put("thinking", aiThinking);
            snap.put("ai", ai);
        } else {
            snap.put("ai", null);
        }
        snap.put("notice", notice);
        snap.put("chat", new ArrayList<Map<String, Object>>(chat));
        snap.put("serverNow", now);
        return Json.stringify(snap);
    }
}
