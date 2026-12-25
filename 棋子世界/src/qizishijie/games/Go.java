package qizishijie.games;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;
import qizishijie.core.Json;

/** 围棋：19 路，中国规则数子，贴目 7.5；含提子、禁入点（自杀）、打劫、三次重复判和、停一手终局。 */
public class Go extends Game {
    public static final int SIZE = 19;
    public static final double KOMI = 7.5;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final Random rnd = new Random();

    public static class State {
        public int[][] board = new int[SIZE][SIZE]; // 0 空 1 黑 2 白
        public char turn = 'b';
        public int capB = 0, capW = 0;
        public int koX = -1, koY = -1;
        public int passes = 0, moveCount = 0;
        public int lastX = -1, lastY = -1;
        public char lastColor = 0;
        public boolean lastPass = false;
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
        public double scoreB = 0, scoreW = 0;
        public boolean scored = false;
        public java.util.HashMap<String, Integer> posCounts = new java.util.HashMap<String, Integer>();
    }

    @Override public String id() { return "go"; }
    @Override public String name() { return "围棋"; }
    @Override public String firstColor() { return "b"; }
    @Override public String secondColor() { return "w"; }

    @Override public Object createState() {
        State s = new State();
        s.posCounts.put(posKey(s), 1);
        return s;
    }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int y = 0; y < SIZE; y++) n.board[y] = s.board[y].clone();
        n.turn = s.turn; n.capB = s.capB; n.capW = s.capW; n.koX = s.koX; n.koY = s.koY;
        n.passes = s.passes; n.moveCount = s.moveCount; n.lastX = s.lastX; n.lastY = s.lastY;
        n.lastColor = s.lastColor; n.lastPass = s.lastPass; n.over = s.over; n.winner = s.winner;
        n.reason = s.reason; n.scoreB = s.scoreB; n.scoreW = s.scoreW; n.scored = s.scored;
        n.posCounts = new java.util.HashMap<String, Integer>(s.posCounts);
        return n;
    }

    private static String posKey(State s) {
        StringBuilder sb = new StringBuilder(SIZE * SIZE + 1);
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) sb.append((char) ('0' + s.board[y][x]));
        return sb.append(s.turn).toString();
    }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static boolean in(int x, int y) { return x >= 0 && x < SIZE && y >= 0 && y < SIZE; }
    private static int stone(char c) { return c == 'b' ? 1 : 2; }
    private static char colorOf(int v) { return v == 1 ? 'b' : 'w'; }

    private static class Group {
        int size, libs, libX, libY;
        List<int[]> stones = new ArrayList<int[]>();
    }

    /** 计算 (x,y) 所在同色连通块的气与大小（不修改棋盘）。 */
    private static Group groupInfo(int[][] b, int x, int y) {
        int color = b[y][x];
        Group g = new Group();
        boolean[][] seen = new boolean[SIZE][SIZE];
        ArrayList<int[]> stack = new ArrayList<int[]>();
        stack.add(new int[]{x, y});
        seen[y][x] = true;
        while (!stack.isEmpty()) {
            int[] p = stack.remove(stack.size() - 1);
            g.size++;
            g.stones.add(p);
            for (int[] d : DIRS) {
                int nx = p[0] + d[0], ny = p[1] + d[1];
                if (!in(nx, ny)) continue;
                if (b[ny][nx] == 0) {
                    g.libs++;
                    g.libX = nx; g.libY = ny;
                } else if (b[ny][nx] == color && !seen[ny][nx]) {
                    seen[ny][nx] = true;
                    stack.add(new int[]{nx, ny});
                }
            }
        }
        return g;
    }

    private static class Sim {
        boolean ok;
        int[][] board;
        int captured;
        int koX = -1, koY = -1;
        int ownSize, ownLibs;
        int capX = -1, capY = -1;
    }

    /** 在棋盘副本上尝试落子；处理提子、自杀、打劫。 */
    private static Sim simulate(int[][] src, int x, int y, char color) {
        Sim r = new Sim();
        if (!in(x, y) || src[y][x] != 0) return r;
        int[][] b = new int[SIZE][];
        for (int i = 0; i < SIZE; i++) b[i] = src[i].clone();
        int c = stone(color), opp = c == 1 ? 2 : 1;
        b[y][x] = c;
        int captured = 0;
        for (int[] d : DIRS) {
            int nx = x + d[0], ny = y + d[1];
            if (!in(nx, ny) || b[ny][nx] != opp) continue;
            Group g = groupInfo(b, nx, ny);
            if (g.libs == 0) {
                for (int[] p : g.stones) {
                    b[p[1]][p[0]] = 0;
                    r.capX = p[0]; r.capY = p[1];
                }
                captured += g.size;
            }
        }
        Group own = groupInfo(b, x, y);
        if (own.libs == 0) return r; // 自杀，非法
        r.ok = true;
        r.board = b;
        r.captured = captured;
        r.ownSize = own.size;
        r.ownLibs = own.libs;
        if (captured == 1 && own.size == 1 && own.libs == 1) {
            r.koX = r.capX; r.koY = r.capY;
        }
        return r;
    }

    private static void score(State n) {
        int black = 0, white = 0;
        boolean[][] seen = new boolean[SIZE][SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (n.board[y][x] == 1) black++;
                else if (n.board[y][x] == 2) white++;
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (n.board[y][x] != 0 || seen[y][x]) continue;
                ArrayList<int[]> stack = new ArrayList<int[]>();
                stack.add(new int[]{x, y});
                seen[y][x] = true;
                int region = 0;
                boolean touchB = false, touchW = false;
                while (!stack.isEmpty()) {
                    int[] p = stack.remove(stack.size() - 1);
                    region++;
                    for (int[] d : DIRS) {
                        int nx = p[0] + d[0], ny = p[1] + d[1];
                        if (!in(nx, ny)) continue;
                        int v = n.board[ny][nx];
                        if (v == 0 && !seen[ny][nx]) { seen[ny][nx] = true; stack.add(new int[]{nx, ny}); }
                        else if (v == 1) touchB = true;
                        else if (v == 2) touchW = true;
                    }
                }
                if (touchB && !touchW) black += region;
                else if (touchW && !touchB) white += region;
            }
        }
        n.scoreB = black;
        n.scoreW = white + KOMI;
        n.scored = true;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        State n = (State) copyState(s);
        boolean pass = Json.bool(Json.asMap(mv).get("pass"));
        if (pass) {
            n.passes++;
            n.lastPass = true;
            n.lastX = -1; n.lastY = -1; n.lastColor = s.turn;
            n.koX = -1; n.koY = -1;
            n.moveCount++;
            if (n.passes >= 2) {
                score(n);
                n.over = true;
                n.winner = n.scoreW > n.scoreB ? 'w' : 'b';
                n.reason = "双方停一手，数子结束";
                return n;
            }
            n.turn = n.turn == 'b' ? 'w' : 'b';
        } else {
            int x = num(mv, "x"), y = num(mv, "y");
            if (!in(x, y)) throw new GameException("落点无效");
            if (n.board[y][x] != 0) throw new GameException("这里已经有棋子了");
            if (x == n.koX && y == n.koY) throw new GameException("打劫：这一手暂时不能在这里落子");
            Sim sim = simulate(n.board, x, y, s.turn);
            if (!sim.ok) throw new GameException("禁入点：这里落子后无气");
            n.board = sim.board;
            n.passes = 0;
            n.lastPass = false;
            n.lastX = x; n.lastY = y; n.lastColor = s.turn;
            n.moveCount++;
            if (s.turn == 'b') n.capB += sim.captured; else n.capW += sim.captured;
            n.koX = sim.koX; n.koY = sim.koY;
            n.turn = s.turn == 'b' ? 'w' : 'b';
        }
        // 全局同形再现到第 3 次（如三劫循环）判和，避免无限循环
        String key = posKey(n);
        int cnt = (n.posCounts.containsKey(key) ? n.posCounts.get(key) : 0) + 1;
        n.posCounts.put(key, cnt);
        if (cnt >= 3) {
            n.over = true;
            n.winner = 0;
            n.reason = "三次重复局面，和棋";
        }
        return n;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        // 围棋合法点过多，前端按空点点击、服务端校验即可
        return new ArrayList<Map<String, Object>>();
    }

    // ---------- AI ----------
    private static List<int[]> candidatePoints(State s) {
        List<int[]> list = new ArrayList<int[]>();
        if (s.moveCount == 0) {
            int[] stars = {3, 9, 15};
            for (int a : stars) for (int b : stars) list.add(new int[]{a, b});
            list.add(new int[]{9, 9});
            return list;
        }
        boolean[][] mark = new boolean[SIZE][SIZE];
        int range = s.moveCount < 12 ? 3 : 2;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (s.board[y][x] == 0) continue;
                for (int dy = -range; dy <= range; dy++) {
                    for (int dx = -range; dx <= range; dx++) {
                        int nx = x + dx, ny = y + dy;
                        if (in(nx, ny) && s.board[ny][nx] == 0) mark[ny][nx] = true;
                    }
                }
            }
        }
        if (s.lastX >= 0) {
            for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
                int nx = s.lastX + dx, ny = s.lastY + dy;
                if (in(nx, ny) && s.board[ny][nx] == 0) mark[ny][nx] = true;
            }
        }
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) if (mark[y][x]) list.add(new int[]{x, y});
        return list;
    }

    private static double evalPoint(State s, int x, int y, char color) {
        if (x == s.koX && y == s.koY) return -9999;
        int c = stone(color), opp = c == 1 ? 2 : 1;
        // 落子前：相邻己方被打吃的块、相邻对方块
        double bonus = 0;
        boolean adjEnemy = false, adjEmpty = false;
        int ownAdjGroups = 0;
        int[][] b0 = s.board;
        for (int[] d : DIRS) {
            int nx = x + d[0], ny = y + d[1];
            if (!in(nx, ny)) continue;
            if (b0[ny][nx] == 0) adjEmpty = true;
            if (b0[ny][nx] == opp) adjEnemy = true;
            if (b0[ny][nx] == c) {
                Group g = groupInfo(b0, nx, ny);
                ownAdjGroups++;
                if (g.libs == 1) bonus += 25 + g.size * 2; // 救自己被打吃的棋
            }
        }
        Sim sim = simulate(b0, x, y, color);
        if (!sim.ok) return -9999;
        if (sim.captured > 0) bonus += 20 + sim.captured * 25;
        if (sim.ownLibs == 1 && sim.captured == 0) bonus -= 30; // 送吃
        // 打吃对方
        for (int[] d : DIRS) {
            int nx = x + d[0], ny = y + d[1];
            if (!in(nx, ny) || sim.board[ny][nx] != opp) continue;
            Group g = groupInfo(sim.board, nx, ny);
            if (g.libs == 1) bonus += 12 + g.size * 2;
        }
        // 位置价值
        int edge = Math.min(Math.min(x, SIZE - 1 - x), Math.min(y, SIZE - 1 - y));
        if (edge == 0) bonus -= 18;
        else if (edge == 1) bonus -= 6;
        else if (edge >= 3 && edge <= 6) bonus += 4;
        if (s.moveCount < 30) {
            double cx = 9, cy = 9;
            bonus += Math.max(0, 10 - (Math.abs(x - cx) + Math.abs(y - cy)) * 0.6);
        }
        // 不填自己的眼
        if (!adjEnemy && !adjEmpty && sim.captured == 0) bonus -= 45;
        // 连接己方
        if (ownAdjGroups >= 2) bonus += 6;
        // 靠近最后一手
        if (s.lastX >= 0) {
            int dist = Math.abs(x - s.lastX) + Math.abs(y - s.lastY);
            if (dist <= 2) bonus += 8;
        }
        bonus += rnd.nextDouble() * 0.5;
        return bonus;
    }

    private static class Cand {
        int x, y; double score;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        char c = color.charAt(0);
        List<int[]> pts = candidatePoints(s);
        List<Cand> scored = new ArrayList<Cand>();
        for (int[] p : pts) {
            double sc = evalPoint(s, p[0], p[1], c);
            if (sc <= -9000) continue;
            Cand cd = new Cand(); cd.x = p[0]; cd.y = p[1]; cd.score = sc;
            scored.add(cd);
        }
        if (scored.isEmpty()) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("pass", Boolean.TRUE);
            return m;
        }
        scored.sort((a, b) -> Double.compare(b.score, a.score));
        Cand pick;
        if ("easy".equals(level)) {
            pick = scored.get(rnd.nextInt(Math.min(6, scored.size())));
        } else if ("hard".equals(level)) {
            int n = Math.min(4, scored.size());
            Cand best = scored.get(0);
            double bestVal = -1e9;
            for (int i = 0; i < n; i++) {
                Cand cd = scored.get(i);
                Sim sim = simulate(s.board, cd.x, cd.y, c);
                double val = cd.score;
                // 一手预判：对方能否马上提掉我们刚下的棋或吃掉相邻被打吃的块
                if (sim.ok) {
                    char opp = c == 'b' ? 'w' : 'b';
                    double oppBest = 0;
                    for (int[] d : DIRS) {
                        int nx = cd.x + d[0], ny = cd.y + d[1];
                        if (!in(nx, ny) || sim.board[ny][nx] == 0) continue;
                        Sim reply = simulate(sim.board, nx, ny, opp);
                        if (reply.ok && reply.captured > 0) oppBest = Math.max(oppBest, reply.captured * 25);
                    }
                    val -= oppBest * 0.7;
                }
                if (val > bestVal) { bestVal = val; best = cd; }
            }
            pick = best;
        } else {
            pick = scored.get(0);
        }
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("x", pick.x); m.put("y", pick.y);
        return m;
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "normal");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        if (Json.bool(Json.asMap(mv).get("pass"))) return "停一手";
        int x = num(mv, "x"), y = num(mv, "y");
        if (x < 0) return "";
        return (char) ('A' + x) + String.valueOf(SIZE - y);
    }

    @Override public Object forceEnd(Object o, String winner, String reason) {
        State n = (State) copyState(o);
        n.over = true; n.winner = winner == null ? 0 : winner.charAt(0); n.reason = reason;
        return n;
    }

    @Override public String stateJson(Object o) {
        State s = (State) o;
        StringBuilder sb = new StringBuilder();
        sb.append("{\"board\":[");
        for (int y = 0; y < SIZE; y++) {
            if (y > 0) sb.append(',');
            sb.append('[');
            for (int x = 0; x < SIZE; x++) { if (x > 0) sb.append(','); sb.append(s.board[y][x]); }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"captures\":{\"b\":").append(s.capB).append(",\"w\":").append(s.capW).append('}');
        sb.append(",\"ko\":");
        if (s.koX < 0) sb.append("null"); else sb.append('[').append(s.koX).append(',').append(s.koY).append(']');
        sb.append(",\"passes\":").append(s.passes).append(",\"moveCount\":").append(s.moveCount);
        sb.append(",\"lastMove\":");
        if (s.moveCount == 0) sb.append("null");
        else if (s.lastPass) sb.append("{\"pass\":true,\"color\":\"").append(s.lastColor).append("\"}");
        else sb.append("{\"x\":").append(s.lastX).append(",\"y\":").append(s.lastY).append(",\"color\":\"").append(s.lastColor).append("\"}");
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append(",\"komi\":").append(KOMI);
        sb.append(",\"score\":");
        if (!s.scored) sb.append("null");
        else sb.append("{\"b\":").append(s.scoreB).append(",\"w\":").append(s.scoreW).append('}');
        sb.append('}');
        return sb.toString();
    }

    @Override public String[][] boardGrid(Object o) {
        int[][] b = ((State) o).board;
        String[][] out = new String[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                if (b[r][c] == 1) out[r][c] = "b";
                else if (b[r][c] == 2) out[r][c] = "w";
            }
        }
        return out;
    }
}
