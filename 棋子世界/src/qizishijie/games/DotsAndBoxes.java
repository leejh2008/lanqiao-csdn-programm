package qizishijie.games;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;

/**
 * 点格棋：4×4 个方格（5×5 个点，共 40 条边），红先黑后。
 * 轮流画一条相邻两点间的边，谁把某个方格的第四条边画完，谁就占据该格并可继续画；
 * 40 条边全部画完时，占格多者胜，8:8 和棋。
 */
public class DotsAndBoxes extends Game {
    public static final int BOX = 4;        // 方格 4×4
    public static final int DOTS = 5;       // 点 5×5
    public static final int HCOUNT = 20, VCOUNT = 20, EDGES = 40;
    private final Random rnd = new Random();

    public static class State {
        public boolean[] h = new boolean[HCOUNT]; // 横边 r*4+c：点(r,c)-(r,c+1)
        public boolean[] v = new boolean[VCOUNT]; // 竖边 20+r*5+c：点(r,c)-(r+1,c)
        public char[][] box = new char[BOX][BOX]; // 0 / r / b
        public int scoreR = 0, scoreB = 0;
        public char turn = 'r';
        public int lastEdge = -1;
        public char lastColor = 0;
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
    }

    @Override public String id() { return "dots"; }
    @Override public String name() { return "点格棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() { return new State(); }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        n.h = s.h.clone(); n.v = s.v.clone();
        for (int r = 0; r < BOX; r++) n.box[r] = s.box[r].clone();
        n.scoreR = s.scoreR; n.scoreB = s.scoreB; n.turn = s.turn;
        n.lastEdge = s.lastEdge; n.lastColor = s.lastColor;
        n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static boolean isH(int e) { return e >= 0 && e < HCOUNT; }
    /** 横边 e=r*4+c 的两端坐标 [r,c]-[r,c+1]。 */
    public static int[] hEdge(int e) { return new int[]{e / BOX, e % BOX}; }
    /** 竖边 e=20+r*5+c 的两端坐标 [r,c]-[r+1,c]。 */
    public static int[] vEdge(int e) { int k = e - HCOUNT; return new int[]{k / DOTS, k % DOTS}; }

    private static boolean boxDone(State s, int r, int c) {
        // 格 (r,c) 的四条边：上 h(r,c)、下 h(r+1,c)、左 v(r,c)、右 v(r,c+1)
        return s.h[r * BOX + c] && s.h[(r + 1) * BOX + c] && s.v[r * DOTS + c] && s.v[r * DOTS + c + 1];
    }

    /** 画上第 e 条边后新完成的格子列表（元素为 {r,c}）。 */
    private static List<int[]> newlyDone(State s, int e) {
        List<int[]> out = new ArrayList<int[]>();
        if (isH(e)) {
            int[] p = hEdge(e);
            int r = p[0], c = p[1];
            if (r > 0 && s.box[r - 1][c] == 0 && boxDone(s, r - 1, c)) out.add(new int[]{r - 1, c});
            if (r < BOX && s.box[r][c] == 0 && boxDone(s, r, c)) out.add(new int[]{r, c});
        } else {
            int[] p = vEdge(e);
            int r = p[0], c = p[1];
            if (c > 0 && s.box[r][c - 1] == 0 && boxDone(s, r, c - 1)) out.add(new int[]{r, c - 1});
            if (c < BOX && s.box[r][c] == 0 && boxDone(s, r, c)) out.add(new int[]{r, c});
        }
        return out;
    }

    private static boolean drawn(State s, int e) { return isH(e) ? s.h[e] : s.v[e - HCOUNT]; }
    private static void draw(State s, int e) { if (isH(e)) s.h[e] = true; else s.v[e - HCOUNT] = true; }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        // 前端点击边，服务端校验
        return new ArrayList<Map<String, Object>>();
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int e = num(mv, "edge");
        if (e < 0 || e >= EDGES) throw new GameException("这条边不存在");
        if (drawn(s, e)) throw new GameException("这条边已经画过了");
        State n = (State) copyState(s);
        draw(n, e);
        List<int[]> got = newlyDone(n, e);
        for (int[] b : got) {
            n.box[b[0]][b[1]] = s.turn;
            if (s.turn == 'r') n.scoreR++; else n.scoreB++;
        }
        n.lastEdge = e; n.lastColor = s.turn;
        int total = 0;
        for (int i = 0; i < EDGES; i++) if (drawn(n, i)) total++;
        if (total >= EDGES) {
            n.over = true;
            if (n.scoreR > n.scoreB) { n.winner = 'r'; n.reason = "全部画完，红 " + n.scoreR + " : " + n.scoreB + " 黑"; }
            else if (n.scoreB > n.scoreR) { n.winner = 'b'; n.reason = "全部画完，黑 " + n.scoreB + " : " + n.scoreR + " 红"; }
            else { n.winner = 0; n.reason = "全部画完，" + n.scoreR + " : " + n.scoreB + " 和棋"; }
        } else if (got.isEmpty()) {
            n.turn = other(s.turn);
        } else {
            n.turn = s.turn; // 占格继续
        }
        return n;
    }

    // ---------- AI ----------
    /** 在 b 视角下：画某边能否立即得格。 */
    private int gain(State s, int e) {
        State t = (State) copyState(s);
        draw(t, e);
        return newlyDone(t, e).size();
    }

    private int oppBestGain(State s, int e, char opp) {
        // 通过 e 之后若换手，对手一步最多能拿几格（粗估）
        State t = (State) copyState(s);
        draw(t, e);
        int best = 0;
        for (int i = 0; i < EDGES; i++) {
            if (drawn(t, i)) continue;
            int g = gain(t, i);
            if (g > best) best = g;
        }
        return best;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        List<Integer> free = new ArrayList<Integer>();
        for (int i = 0; i < EDGES; i++) if (!drawn(s, i)) free.add(i);
        if (free.isEmpty()) return null;
        if ("easy".equals(level)) {
            if (rnd.nextInt(100) < 55) return edgeMove(free.get(rnd.nextInt(free.size())));
            // 其余时候尽量拿格
        }
        int bestE = free.get(0), bestV = Integer.MIN_VALUE;
        for (int e : free) {
            int g = gain(s, e);
            int v;
            if (g > 0) {
                v = 1000 * g;
                // 能连拿很爽，但若有多条可选，优先选代价小的；简单加一点位置随机
                v += rnd.nextInt(3);
            } else {
                int danger = oppBestGain(s, e, other(color.charAt(0)));
                v = -danger * 100;
                if ("hard".equals(level)) {
                    // 避免给对手 3 边格：检查画完这条边后是否让某个空格变成 3 边
                    State t = (State) copyState(s);
                    draw(t, e);
                    int three = 0;
                    for (int r = 0; r < BOX; r++) for (int c = 0; c < BOX; c++) {
                        if (t.box[r][c] != 0) continue;
                        int cnt = 0;
                        if (t.h[r * BOX + c]) cnt++;
                        if (t.h[(r + 1) * BOX + c]) cnt++;
                        if (t.v[r * DOTS + c]) cnt++;
                        if (t.v[r * DOTS + c + 1]) cnt++;
                        if (cnt == 3) three++;
                    }
                    v -= three * 35;
                }
            }
            if (v > bestV) { bestV = v; bestE = e; }
        }
        if ("normal".equals(level) && rnd.nextInt(100) < 12) bestE = free.get(rnd.nextInt(free.size()));
        return edgeMove(bestE);
    }

    private static Map<String, Object> edgeMove(int e) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("edge", e);
        return m;
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "hard");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        int e = num(mv, "edge");
        if (e < 0) return "";
        State s = (State) o;
        String who = colorLabel(String.valueOf(s.turn));
        if (isH(e)) {
            int[] p = hEdge(e);
            return who + "画横线 第 " + (p[0] + 1) + " 行 第 " + (p[1] + 1) + " 段";
        }
        int[] p = vEdge(e);
        return who + "画竖线 第 " + (p[1] + 1) + " 列 第 " + (p[0] + 1) + " 段";
    }

    @Override public Object forceEnd(Object o, String winner, String reason) {
        State n = (State) copyState(o);
        n.over = true; n.winner = winner == null ? 0 : winner.charAt(0); n.reason = reason;
        return n;
    }

    @Override public String stateJson(Object o) {
        State s = (State) o;
        StringBuilder sb = new StringBuilder();
        sb.append("{\"h\":[");
        for (int r = 0; r < DOTS; r++) {
            if (r > 0) sb.append(',');
            sb.append('[');
            for (int c = 0; c < BOX; c++) { if (c > 0) sb.append(','); sb.append(s.h[r * BOX + c] ? 1 : 0); }
            sb.append(']');
        }
        sb.append("],\"v\":[");
        for (int r = 0; r < BOX; r++) {
            if (r > 0) sb.append(',');
            sb.append('[');
            for (int c = 0; c < DOTS; c++) { if (c > 0) sb.append(','); sb.append(s.v[r * DOTS + c] ? 1 : 0); }
            sb.append(']');
        }
        sb.append("],\"boxes\":[");
        for (int r = 0; r < BOX; r++) {
            if (r > 0) sb.append(',');
            sb.append('[');
            for (int c = 0; c < BOX; c++) {
                if (c > 0) sb.append(',');
                char b = s.box[r][c];
                sb.append(b == 'r' ? 1 : (b == 'b' ? 2 : 0));
            }
            sb.append(']');
        }
        sb.append("],\"score\":{\"r\":").append(s.scoreR).append(",\"b\":").append(s.scoreB).append('}');
        sb.append(",\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"lastEdge\":").append(s.lastEdge).append(",\"lastColor\":").append(s.lastColor == 0 ? "null" : "\"" + s.lastColor + "\"");
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
