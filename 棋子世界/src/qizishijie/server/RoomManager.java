package qizishijie.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import qizishijie.core.Clock;
import qizishijie.core.Game;
import qizishijie.core.GameException;
import qizishijie.core.Games;
import qizishijie.core.Json;

/** 房间管理 + 对局状态机 + 计时 + SSE 推送。所有规则以服务端为准。 */
public class RoomManager {
    private final Map<String, Room> rooms = new ConcurrentHashMap<String, Room>();
    private final ScheduledExecutorService timerExec = Executors.newScheduledThreadPool(2);
    private final ExecutorService aiExec = Executors.newCachedThreadPool();
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public RoomManager() {
        timerExec.scheduleAtFixedRate(new Runnable() {
            public void run() { cleanup(); }
        }, 60, 60, TimeUnit.SECONDS);
        timerExec.scheduleAtFixedRate(new Runnable() {
            public void run() { sweepOffline(); }
        }, 5, 4, TimeUnit.SECONDS);
    }

    private static String newCode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            sb.append(CODE_CHARS.charAt((int) (Math.random() * CODE_CHARS.length())));
        }
        return sb.toString();
    }

    public Room get(String code) {
        if (code == null) return null;
        return rooms.get(code.toUpperCase());
    }

    // ---------- 创建与加入 ----------
    public Room createOnline(String gameId, String name) throws GameException {
        return createOnline(gameId, name, 0);
    }

    /** minutes：发起人选择的总时长（分钟），<=0 用棋种默认。 */
    public Room createOnline(String gameId, String name, int minutes) throws GameException {
        Game game = Games.byId(gameId);
        if (game == null) throw new GameException("不支持的棋种");
        Room r = new Room();
        String code;
        do { code = newCode(); } while (rooms.containsKey(code));
        r.code = code;
        r.mode = "online";
        r.gameId = gameId;
        r.game = game;
        r.host = new Room.Seat();
        r.host.role = "host";
        r.host.token = UUID.randomUUID().toString();
        r.host.name = cleanName(name, "房主");
        r.host.color = game.firstColor();
        r.state = game.createState();
        r.mainMs = minutesToMs(minutes);
        r.clock = Clock.create(gameId, r.mainMs);
        r.status = "waiting";
        rooms.put(code, r);
        return r;
    }

    public Room.Seat join(String code, String name) throws GameException {
        Room r = get(code);
        if (r == null || !"online".equals(r.mode)) throw new GameException("房间不存在");
        synchronized (r) {
            if (r.guest != null) throw new GameException("房间已满");
            if (!"waiting".equals(r.status)) throw new GameException("对局已经开始");
            r.guest = new Room.Seat();
            r.guest.role = "guest";
            r.guest.token = UUID.randomUUID().toString();
            r.guest.name = cleanName(name, "挑战者");
            r.guest.color = r.game.secondColor();
            r.status = "playing";
            r.clock.turnStart = System.currentTimeMillis();
            r.lastActivity = System.currentTimeMillis();
            setNotice(r, "all", "对方已加入，对局开始");
            armTimer(r);
            broadcast(r);
            return r.guest;
        }
    }

    public Room createLocal(String gameId, String mode, String name, String difficulty, String playerColor) throws GameException {
        return createLocal(gameId, mode, name, difficulty, playerColor, 0);
    }

    public Room createLocal(String gameId, String mode, String name, String difficulty, String playerColor, int minutes) throws GameException {
        Game game = Games.byId(gameId);
        if (game == null) throw new GameException("不支持的棋种");
        if (!"local".equals(mode) && !"ai".equals(mode)) throw new GameException("模式无效");
        Room r = new Room();
        String code;
        do { code = newCode(); } while (rooms.containsKey(code));
        r.code = code;
        r.mode = mode;
        r.gameId = gameId;
        r.game = game;
        String first = game.firstColor(), second = game.secondColor();
        String pColor = first;
        if ("ai".equals(mode)) {
            if (second.equals(playerColor)) pColor = second;
            r.aiLevel = ("easy".equals(difficulty) || "hard".equals(difficulty)) ? difficulty : "normal";
            r.aiColor = pColor.equals(first) ? second : first;
        }
        r.host = new Room.Seat();
        r.host.role = "host";
        r.host.token = UUID.randomUUID().toString();
        r.host.name = cleanName(name, "玩家");
        r.host.color = pColor;
        r.guest = new Room.Seat();
        r.guest.role = "guest";
        r.guest.token = null;
        r.guest.color = pColor.equals(first) ? second : first;
        r.guest.name = "ai".equals(mode) ? "AI 棋手" : "玩家二";
        r.guest.connected = true;
        r.state = game.createState();
        r.mainMs = minutesToMs(minutes);
        r.clock = Clock.create(gameId, r.mainMs);
        r.status = "playing";
        if ("ai".equals(mode) && game.turn(r.state).equals(r.aiColor)) {
            r.aiThinking = true;
            submitAi(r);
        }
        armTimer(r);
        rooms.put(code, r);
        return r;
    }

    private static long minutesToMs(int minutes) {
        if (minutes <= 0) return 0;
        int m = Math.min(180, Math.max(1, minutes));
        return m * 60000L;
    }

    private static String cleanName(String name, String def) {
        if (name == null) return def;
        String s = name.trim();
        if (s.isEmpty()) return def;
        if (s.length() > 12) s = s.substring(0, 12);
        return s;
    }

    private static String levelLabel(String level) {
        if ("easy".equals(level)) return "简单";
        if ("hard".equals(level)) return "困难";
        return "普通";
    }

    // ---------- SSE 连接 ----------
    public void connect(Room r, Room.Seat seat, SseClient client) {
        synchronized (r) {
            seat.sse = client;
            seat.connected = true;
            seat.lastSeen = System.currentTimeMillis();
            r.lastActivity = seat.lastSeen;
            broadcast(r);
        }
    }

    public void disconnect(Room r, Room.Seat seat, SseClient client) {
        synchronized (r) {
            if (seat.sse != client) return;
            seat.sse = null;
            seat.connected = false;
            r.lastActivity = System.currentTimeMillis();
            if ("online".equals(r.mode) && "playing".equals(r.status)) {
                Room.Seat opp = r.opponent(seat);
                if (opp != null) setNotice(r, opp.role, "对方掉线了，等待重连…");
            }
            broadcast(r);
        }
    }

    public void broadcast(Room r) {
        synchronized (r) {
            r.version++;
            String snap = r.buildSnapshot();
            String msg = "id: " + r.seq + "\ndata: " + snap + "\n\n";
            if (r.host != null && r.host.sse != null) r.host.sse.offer(msg);
            if (r.guest != null && r.guest.sse != null) r.guest.sse.offer(msg);
            r.notifyAll();
        }
    }

    /**
     * 长轮询：阻塞直到房间版本变化或超时，返回最新快照。
     * 用于代理会缓冲 SSE 的场景（例如 cloudflared 隧道），响应完整、不依赖流式传输。
     */
    public String longPoll(Room r, Room.Seat seat, long since, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        synchronized (r) {
            long now = System.currentTimeMillis();
            boolean becameOnline = !seat.connected;
            seat.lastSeen = now;
            seat.connected = true;
            r.lastActivity = now;
            if (becameOnline) {
                if ("online".equals(r.mode) && "playing".equals(r.status)) {
                    Room.Seat opp = r.opponent(seat);
                    if (opp != null && opp.connected) setNotice(r, opp.role, "对方已重新连接");
                }
                broadcast(r);
            }
            while (r.version == since) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0) break;
                try { r.wait(left); } catch (InterruptedException e) { break; }
            }
            return r.buildSnapshot();
        }
    }

    /** 定期把长时间没有轮询的座位标记为离线。 */
    private void sweepOffline() {
        long now = System.currentTimeMillis();
        for (Room r : rooms.values()) {
            synchronized (r) {
                boolean changed = false;
                Room.Seat[] seats = { r.host, r.guest };
                for (Room.Seat seat : seats) {
                    if (seat == null || seat.token == null || seat.sse != null) continue;
                    if (!seat.connected) continue;
                    if (seat.lastSeen > 0 && now - seat.lastSeen > 15000) {
                        seat.connected = false;
                        changed = true;
                        if ("online".equals(r.mode) && "playing".equals(r.status)) {
                            Room.Seat opp = r.opponent(seat);
                            if (opp != null) setNotice(r, opp.role, "对方暂时离线，等待重连…");
                        }
                    }
                }
                if (changed) broadcast(r);
            }
        }
    }

    public String publicInfo(Room r) {
        synchronized (r) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("ok", true);
            m.put("code", r.code);
            m.put("game", r.gameId);
            m.put("gameName", r.game.name());
            m.put("mode", r.mode);
            m.put("hostName", r.host == null ? "" : r.host.name);
            m.put("status", r.status);
            m.put("canJoin", "online".equals(r.mode) && r.guest == null && "waiting".equals(r.status));
            return Json.stringify(m);
        }
    }

    public String snapshot(Room r) {
        synchronized (r) {
            return r.buildSnapshot();
        }
    }

    // ---------- 计时 ----------
    private void cancelTimer(Room r) {
        if (r.timerFuture != null) {
            r.timerFuture.cancel(false);
            r.timerFuture = null;
        }
    }

    private void armTimer(Room r) {
        cancelTimer(r);
        if (!"playing".equals(r.status)) return;
        final String cur = r.game.turn(r.state);
        long now = System.currentTimeMillis();
        long elapsed = now - r.clock.turnStart;
        boolean periodPhase = "byo".equals(r.clock.kind) && r.clock.rem(cur) <= 0;
        long ms;
        if ("byo".equals(r.clock.kind)) {
            ms = (periodPhase ? r.clock.periodMs : r.clock.rem(cur)) - elapsed;
        } else {
            ms = r.clock.rem(cur) - elapsed;
        }
        // 主时阶段：单步思考不超过 moveLimitMs（读秒阶段每步本身只有 30 秒）
        if (!periodPhase && r.clock.moveLimitMs > 0) {
            long limitLeft = r.clock.moveLimitMs - elapsed;
            if (limitLeft < ms) ms = limitLeft;
        }
        if (ms < 0) ms = 0;
        r.timerFuture = timerExec.schedule(new Runnable() {
            public void run() { onTimer(r); }
        }, ms, TimeUnit.MILLISECONDS);
    }

    private void onTimer(Room r) {
        synchronized (r) {
            if (!"playing".equals(r.status)) return;
            String cur = r.game.turn(r.state);
            long now = System.currentTimeMillis();
            Clock c = r.clock;
            long elapsed = now - c.turnStart;
            boolean periodPhase = "byo".equals(c.kind) && c.rem(cur) <= 0;
            // 单步思考超过上限：直接判负（读秒阶段以每步读秒时间为准）
            if (!periodPhase && c.moveLimitMs > 0 && elapsed >= c.moveLimitMs) {
                finish(r, r.game.other(cur), "单步超时判负");
                return;
            }
            if ("byo".equals(c.kind)) {
                if (c.rem(cur) > 0) {
                    c.setRem(cur, 0);
                    c.turnStart = now;
                    setNotice(r, "all", seatNameByColor(r, cur) + " 进入读秒（每步 30 秒，共 3 次）");
                    broadcast(r);
                    armTimer(r);
                } else {
                    int p = c.per(cur) - 1;
                    c.setPer(cur, p);
                    if (p <= 0) {
                        finish(r, r.game.other(cur), "超时判负");
                    } else {
                        c.turnStart = now;
                        setNotice(r, "all", seatNameByColor(r, cur) + " 读秒超时，还剩 " + p + " 次");
                        broadcast(r);
                        armTimer(r);
                    }
                }
            } else {
                finish(r, r.game.other(cur), "超时判负");
            }
        }
    }

    // ---------- 动作入口 ----------
    public void handleAction(Room r, String token, Map<String, Object> action) throws GameException {
        Room.Seat seat = r.seatByToken(token);
        if (seat == null) throw new GameException("身份已失效，请重新进入房间");
        String type = Json.str(action.get("type"), "");
        synchronized (r) {
            r.lastActivity = System.currentTimeMillis();
            if ("move".equals(type)) {
                doMove(r, seat, Json.asMap(action.get("move")));
            } else if ("resign".equals(type)) {
                doResign(r, seat, action);
            } else if ("hint-request".equals(type)) {
                reqHint(r, seat);
            } else if ("hint-response".equals(type)) {
                resHint(r, seat, action);
            } else if ("hint".equals(type)) {
                localHint(r, seat);
            } else if ("undo-request".equals(type)) {
                reqPending(r, seat, "undo");
            } else if ("undo-response".equals(type)) {
                resUndo(r, seat, action);
            } else if ("undo".equals(type)) {
                localUndo(r);
            } else if ("draw-request".equals(type)) {
                reqPending(r, seat, "draw");
            } else if ("draw-response".equals(type)) {
                resDraw(r, seat, action);
            } else if ("draw".equals(type)) {
                finish(r, null, "双方同意和棋");
            } else if ("restart-request".equals(type)) {
                reqPending(r, seat, "restart");
            } else if ("restart-response".equals(type)) {
                resRestart(r, seat, action);
            } else if ("restart".equals(type)) {
                resetGame(r);
            } else if ("urge".equals(type)) {
                doUrge(r, seat);
            } else if ("chat".equals(type)) {
                doChat(r, seat, action);
            } else {
                throw new GameException("未知操作");
            }
        }
    }

    private void doMove(Room r, Room.Seat seat, Map<String, Object> move) throws GameException {
        if (!"playing".equals(r.status)) {
            throw new GameException("waiting".equals(r.status) ? "等待对方加入房间" : "对局已经结束");
        }
        String turn = r.game.turn(r.state);
        if ("online".equals(r.mode) || "ai".equals(r.mode)) {
            if (!seat.color.equals(turn)) throw new GameException("还没轮到你");
        }
        if ("ai".equals(r.mode) && r.aiThinking) throw new GameException("AI 正在思考，请稍等");
        if (move == null || move.isEmpty()) throw new GameException("着法无效");
        applyMoveCore(r, move);
    }

    private void applyMoveCore(Room r, Map<String, Object> move) throws GameException {
        Object prev = r.state;
        Object next = r.game.applyMove(prev, move);
        String label = r.game.moveLabel(prev, move);
        String mover = r.game.turn(prev);
        long now = System.currentTimeMillis();
        r.clock.applyMove(mover, now);
        r.history.add(prev);
        r.labels.add(label);
        r.state = next;
        recordCaptures(r, prev, next, mover);
        r.hint = null;
        r.pendingType = null;
        r.pendingBy = null;
        // 规则提醒（如象棋长将警告）：发给对应座位，前端弹窗
        for (Map<String, Object> a : r.game.stepAlerts(next)) {
            String color = Json.str(a.get("color"), "");
            Room.Seat target = r.seatByColor(color);
            String role = "local".equals(r.mode) ? "host" : (target == null ? "all" : target.role);
            setNotice(r, role, Json.str(a.get("text"), "请注意规则"), true, "warn");
        }
        if (r.game.isOver(next)) {
            r.status = "over";
            cancelTimer(r);
            setNotice(r, "all", resultText(r));
        } else {
            armTimer(r);
            if ("ai".equals(r.mode) && r.game.turn(next).equals(r.aiColor)) {
                r.aiThinking = true;
                submitAi(r);
            }
        }
        broadcast(r);
    }

    private void submitAi(final Room r) {
        final Object stateRef = r.state;
        final String color = r.aiColor;
        final String level = r.aiLevel;
        final Game game = r.game;
        aiExec.submit(new Runnable() {
            public void run() {
                try { Thread.sleep(380); } catch (InterruptedException e) { return; }
                Map<String, Object> mv = null;
                try { mv = game.aiMove(stateRef, color, level); } catch (Exception e) { mv = null; }
                synchronized (r) {
                    r.aiThinking = false;
                    if (!"playing".equals(r.status) || r.state != stateRef || game.isOver(r.state) || mv == null) {
                        broadcast(r);
                        return;
                    }
                    try {
                        applyMoveCore(r, mv);
                    } catch (GameException e) {
                        broadcast(r);
                    }
                }
            }
        });
    }

    private void doResign(Room r, Room.Seat seat, Map<String, Object> action) throws GameException {
        if (!"playing".equals(r.status)) throw new GameException("当前不能认输");
        String loser = seat.color;
        if ("local".equals(r.mode)) {
            String c = Json.str(action.get("color"), "");
            if (Game.isColor(c)) loser = c;
        }
        finish(r, r.game.other(loser), "认输");
    }

    // ---------- 催一催 / 对局聊天 ----------
    private void doUrge(Room r, Room.Seat seat) throws GameException {
        if (!"online".equals(r.mode)) throw new GameException("只有联网对局可以催对方");
        if (!"playing".equals(r.status)) throw new GameException("对局进行中才能催对方");
        Room.Seat opp = r.opponent(seat);
        if (opp == null) throw new GameException("对方还没加入房间");
        if (!r.game.turn(r.state).equals(opp.color)) throw new GameException("现在轮到你了，快落子吧");
        long now = System.currentTimeMillis();
        long left = 15000 - (now - r.lastUrgeAt);
        if (left > 0) throw new GameException("刚催过啦，" + ((left + 999) / 1000) + " 秒后再试");
        r.lastUrgeAt = now;
        setNotice(r, opp.role, seat.name + " 催你快落子啦～", false, "urge");
        broadcast(r);
    }

    private void doChat(Room r, Room.Seat seat, Map<String, Object> action) throws GameException {
        if ("local".equals(r.mode)) throw new GameException("同屏双人模式不需要聊天");
        String text = Json.str(action.get("text"), "");
        text = text.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        if (text.isEmpty()) throw new GameException("消息不能为空");
        if (text.length() > 60) text = text.substring(0, 60);
        long now = System.currentTimeMillis();
        if (now - r.lastChatAt < 600) throw new GameException("发得太快了，慢一点");
        r.lastChatAt = now;
        Map<String, Object> msg = new LinkedHashMap<String, Object>();
        msg.put("id", ++r.chatSeq);
        msg.put("role", seat.role);
        msg.put("name", seat.name);
        msg.put("color", seat.color);
        msg.put("text", text);
        msg.put("t", now);
        r.chat.add(msg);
        while (r.chat.size() > 40) r.chat.remove(0);
        broadcast(r);
    }

    // ---------- 提示 ----------
    private void reqHint(Room r, Room.Seat seat) throws GameException {
        if (!"online".equals(r.mode)) throw new GameException("当前模式不需要申请提示");
        if (!"playing".equals(r.status)) throw new GameException("对局进行中才能使用提示");
        if (!r.game.turn(r.state).equals(seat.color)) throw new GameException("轮到你时才能申请提示");
        if (r.pendingType != null) throw new GameException("已有待处理的申请");
        r.pendingSeq++;
        r.pendingType = "hint";
        r.pendingBy = seat.role;
        broadcast(r);
    }

    private void resHint(Room r, Room.Seat seat, Map<String, Object> action) throws GameException {
        if (!"hint".equals(r.pendingType)) throw new GameException("没有待处理的提示申请");
        if (seat.role.equals(r.pendingBy)) throw new GameException("需要对方来确认");
        boolean accept = Json.bool(action.get("accept"));
        String requesterRole = r.pendingBy;
        r.pendingType = null;
        r.pendingBy = null;
        if (accept) {
            Room.Seat requester = r.seatOf(requesterRole);
            setHint(r, requesterRole, requester.color);
            setNotice(r, "all", "对方同意了提示申请");
        } else {
            setNotice(r, requesterRole, "对方拒绝了你的提示申请");
        }
        broadcast(r);
    }

    private void localHint(Room r, Room.Seat seat) throws GameException {
        if (!"playing".equals(r.status)) throw new GameException("对局进行中才能使用提示");
        if ("local".equals(r.mode)) {
            String color = r.game.turn(r.state);
            setHint(r, "host", color);
        } else {
            if (r.aiThinking) throw new GameException("AI 正在思考，请稍等");
            if (!r.game.turn(r.state).equals(r.host.color)) throw new GameException("轮到你时才能使用提示");
            setHint(r, "host", r.host.color);
        }
        broadcast(r);
    }

    private void setHint(Room r, String forRole, String color) throws GameException {
        Map<String, Object> mv = r.game.hint(r.state, color);
        if (mv == null) throw new GameException("当前局面没有可提示的着法");
        Map<String, Object> h = new LinkedHashMap<String, Object>();
        h.put("id", ++r.hintSeq);
        h.put("for", forRole);
        h.put("color", color);
        h.put("move", mv);
        r.hint = h;
    }

    // ---------- 悔棋 / 和棋 / 重开 ----------
    private void reqPending(Room r, Room.Seat seat, String type) throws GameException {
        if (!"online".equals(r.mode)) throw new GameException("当前模式不需要申请");
        if (r.pendingType != null) throw new GameException("已有待处理的申请");
        if ("undo".equals(type)) {
            if (!"playing".equals(r.status)) throw new GameException("对局进行中才能悔棋");
            if (r.history.isEmpty()) throw new GameException("还没有可悔的棋");
        }
        if ("draw".equals(type) && !"playing".equals(r.status)) throw new GameException("对局已经结束");
        if ("restart".equals(type) && !"over".equals(r.status)) throw new GameException("对局结束后才能重开");
        r.pendingSeq++;
        r.pendingType = type;
        r.pendingBy = seat.role;
        broadcast(r);
    }

    private void resUndo(Room r, Room.Seat seat, Map<String, Object> action) throws GameException {
        if (!"undo".equals(r.pendingType)) throw new GameException("没有待处理的悔棋申请");
        if (seat.role.equals(r.pendingBy)) throw new GameException("需要对方来确认");
        boolean accept = Json.bool(action.get("accept"));
        String requester = r.pendingBy;
        r.pendingType = null;
        r.pendingBy = null;
        if (accept) {
            restoreOne(r);
            setNotice(r, "all", "对方同意了悔棋");
            armTimer(r);
        } else {
            setNotice(r, requester, "对方拒绝了悔棋请求");
        }
        broadcast(r);
    }

    /**
     * 对比落子前后盘面：原先属于对方、现在不在该格的棋子，就是本手被吃掉的棋子
     * （该格被吃掉后可能变成空格，也可能被吃子方占据）。
     * 己方棋子只是移动（走子、易位、王棋升变），颜色等于落子方，直接跳过。
     * 围棋提子整块消失会逐个记下。
     */
    private void recordCaptures(Room r, Object prev, Object next, String mover) {
        String[][] a = r.game.boardGrid(prev);
        String[][] b = r.game.boardGrid(next);
        int added = 0;
        int ply = r.labels.size();
        if (a != null && b != null) {
            int rows = Math.min(a.length, b.length);
            for (int y = 0; y < rows; y++) {
                if (a[y] == null || b[y] == null) continue;
                int cols = Math.min(a[y].length, b[y].length);
                for (int x = 0; x < cols; x++) {
                    String before = a[y][x];
                    if (before == null) continue;
                    String color = before.substring(0, 1).toLowerCase();
                    if (color.equals(mover)) continue;
                    if (before.equals(b[y][x])) continue; // 还停在原地，没被吃
                    Map<String, Object> c = new LinkedHashMap<String, Object>();
                    c.put("color", color);
                    c.put("piece", before);
                    c.put("ply", ply);
                    c.put("x", x);
                    c.put("y", y);
                    r.captures.add(c);
                    added++;
                }
            }
        }
        r.capCounts.add(added);
    }

    private void restoreOne(Room r) {
        if (r.history.isEmpty()) return;
        r.state = r.history.remove(r.history.size() - 1);
        if (!r.labels.isEmpty()) r.labels.remove(r.labels.size() - 1);
        if (!r.capCounts.isEmpty()) {
            int n = r.capCounts.remove(r.capCounts.size() - 1);
            for (int i = 0; i < n && !r.captures.isEmpty(); i++) r.captures.remove(r.captures.size() - 1);
        }
        r.clock.turnStart = System.currentTimeMillis();
        r.hint = null;
        r.status = "playing";
        r.aiThinking = false;
    }

    private void localUndo(Room r) throws GameException {
        if ("online".equals(r.mode)) throw new GameException("联网对局请发送悔棋申请");
        if ("ai".equals(r.mode) && r.aiThinking) throw new GameException("AI 正在思考，请稍等");
        if (r.history.isEmpty()) throw new GameException("还没有可悔的棋");
        cancelTimer(r);
        restoreOne(r);
        if ("ai".equals(r.mode)) {
            while (!r.history.isEmpty() && !r.game.turn(r.state).equals(r.host.color)) {
                restoreOne(r);
            }
            if (r.game.turn(r.state).equals(r.aiColor)) {
                r.aiThinking = true;
                submitAi(r);
            }
        }
        armTimer(r);
        setNotice(r, "all", "已悔棋");
        broadcast(r);
    }

    private void resDraw(Room r, Room.Seat seat, Map<String, Object> action) throws GameException {
        if (!"draw".equals(r.pendingType)) throw new GameException("没有待处理的求和申请");
        if (seat.role.equals(r.pendingBy)) throw new GameException("需要对方来确认");
        boolean accept = Json.bool(action.get("accept"));
        String requester = r.pendingBy;
        r.pendingType = null;
        r.pendingBy = null;
        if (accept) {
            finish(r, null, "双方同意和棋");
        } else {
            setNotice(r, requester, "对方拒绝了和棋请求");
            broadcast(r);
        }
    }

    private void resRestart(Room r, Room.Seat seat, Map<String, Object> action) throws GameException {
        if (!"restart".equals(r.pendingType)) throw new GameException("没有待处理的重开申请");
        if (seat.role.equals(r.pendingBy)) throw new GameException("需要对方来确认");
        boolean accept = Json.bool(action.get("accept"));
        String requester = r.pendingBy;
        r.pendingType = null;
        r.pendingBy = null;
        if (accept) {
            resetGame(r);
        } else {
            setNotice(r, requester, "对方拒绝了再来一局");
            broadcast(r);
        }
    }

    private void resetGame(Room r) {
        cancelTimer(r);
        r.state = r.game.createState();
        r.history.clear();
        r.labels.clear();
        r.captures.clear();
        r.capCounts.clear();
        r.clock = Clock.create(r.gameId, r.mainMs);
        r.hint = null;
        r.pendingType = null;
        r.pendingBy = null;
        r.aiThinking = false;
        r.status = ("online".equals(r.mode) && r.guest == null) ? "waiting" : "playing";
        if ("playing".equals(r.status)) {
            if ("ai".equals(r.mode) && r.game.turn(r.state).equals(r.aiColor)) {
                r.aiThinking = true;
                submitAi(r);
            }
            armTimer(r);
        }
        setNotice(r, "all", "新的一局开始");
        broadcast(r);
    }

    private void finish(Room r, String winner, String reason) {
        r.state = r.game.forceEnd(r.state, winner, reason);
        r.status = "over";
        r.pendingType = null;
        r.pendingBy = null;
        r.hint = null;
        r.aiThinking = false;
        cancelTimer(r);
        setNotice(r, "all", resultText(r));
        broadcast(r);
    }

    private String resultText(Room r) {
        String w = r.game.winner(r.state);
        String reason = r.game.reason(r.state);
        if (w == null) return reason == null ? "对局结束" : reason;
        String name = seatNameByColor(r, w);
        return name + " 获胜（" + (reason == null ? "结束" : reason) + "）";
    }

    private String seatNameByColor(Room r, String color) {
        Room.Seat s = r.seatByColor(color);
        if (s != null && s.name != null) return s.name;
        return r.game.colorLabel(color);
    }

    private void setNotice(Room r, String to, String text) {
        setNotice(r, to, text, false, "info");
    }

    private void setNotice(Room r, String to, String text, boolean warn, String kind) {
        Map<String, Object> n = new LinkedHashMap<String, Object>();
        n.put("id", ++r.noticeSeq);
        n.put("to", to);
        n.put("text", text);
        n.put("warn", warn);
        n.put("kind", kind);
        r.notice = n;
    }

    private void cleanup() {
        long now = System.currentTimeMillis();
        List<String> dead = new ArrayList<String>();
        for (Map.Entry<String, Room> e : rooms.entrySet()) {
            Room r = e.getValue();
            if (now - r.lastActivity > 2L * 60 * 60 * 1000) dead.add(e.getKey());
        }
        for (String code : dead) {
            Room r = rooms.remove(code);
            if (r != null) {
                synchronized (r) { cancelTimer(r); }
            }
        }
    }
}
