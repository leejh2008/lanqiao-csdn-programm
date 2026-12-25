package qizishijie.games;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;
import qizishijie.core.Json;

/**
 * 中国跳棋（两人版）：六角星 121 格，红先黑后；红方在下方、目标为顶部三角，黑方在上方、目标为底部三角。
 * 每回合可把一枚棋子走到相邻空位，或连续跳过相邻棋子（可连跳），先把 10 枚棋子全部送入对面三角者胜。
 * 棋盘用 17 行表示：第 r 行有 LEN[r] 格，几何位置 x2 = LEFT2[r] + 2*c（半格单位），六角格 6 个方向。
 */
public class CnCheckers extends Game {
    public static final int ROWS = 17;
    public static final int[] LEN = {1, 2, 3, 4, 13, 12, 11, 10, 9, 10, 11, 12, 13, 4, 3, 2, 1};
    private static final int[] LEFT2 = {12, 11, 10, 9, 0, 1, 2, 3, 4, 3, 2, 1, 0, 9, 10, 11, 12};
    private static final int[][] STEP = {{2, 0}, {-2, 0}, {1, -1}, {1, 1}, {-1, -1}, {-1, 1}}; // dx2, dr
    public static final int[] OFF = new int[ROWS];
    public static final int TOTAL;
    public static final int[] ROW_OF, COL_OF;
    private static final int[][] NBR; // 每格 6 个方向的邻格下标，无效为 -1
    private static final int[] DIST_TOP, DIST_BOT; // 到顶部三角 / 底部三角的最少步数
    private final Random rnd = new Random();

    static {
        int off = 0;
        for (int r = 0; r < ROWS; r++) { OFF[r] = off; off += LEN[r]; }
        TOTAL = off;
        ROW_OF = new int[TOTAL];
        COL_OF = new int[TOTAL];
        HashMap<Integer, Integer> key = new HashMap<Integer, Integer>();
        int idx = 0;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < LEN[r]; c++) {
                ROW_OF[idx] = r;
                COL_OF[idx] = c;
                key.put(r * 64 + LEFT2[r] + 2 * c, idx);
                idx++;
            }
        }
        NBR = new int[TOTAL][6];
        for (int i = 0; i < TOTAL; i++) {
            int r = ROW_OF[i], x2 = LEFT2[r] + 2 * COL_OF[i];
            for (int d = 0; d < 6; d++) {
                int nr = r + STEP[d][1], nx2 = x2 + STEP[d][0];
                Integer ni = (nr < 0 || nr >= ROWS) ? null : key.get(nr * 64 + nx2);
                NBR[i][d] = ni == null ? -1 : ni;
            }
        }
        DIST_TOP = bfs(new boolean[]{true});
        DIST_BOT = bfs(new boolean[]{false});
    }

    /** 从目标三角（top=true 为第 0~3 行，否则第 13~16 行）反向 BFS 求各格最少步数。 */
    private static int[] bfs(boolean[] flag) {
        boolean top = flag[0];
        int[] dist = new int[TOTAL];
        for (int i = 0; i < TOTAL; i++) dist[i] = 99;
        ArrayList<Integer> q = new ArrayList<Integer>();
        for (int i = 0; i < TOTAL; i++) {
            int r = ROW_OF[i];
            if ((top && r <= 3) || (!top && r >= 13)) { dist[i] = 0; q.add(i); }
        }
        for (int h = 0; h < q.size(); h++) {
            int cur = q.get(h);
            for (int d = 0; d < 6; d++) {
                int n = NBR[cur][d];
                if (n >= 0 && dist[n] > dist[cur] + 1) { dist[n] = dist[cur] + 1; q.add(n); }
            }
        }
        return dist;
    }

    public static class State {
        public char[][] board = new char[ROWS][]; // 每行 LEN[r] 个：'.' 空 'r' 红 'b' 黑
        public char turn = 'r';
        public int count = 0;
        public int lfr = -1, lfc = -1;
        public List<int[]> lpath = new ArrayList<int[]>();
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
    }

    @Override public String id() { return "cncheckers"; }
    @Override public String name() { return "中国跳棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() {
        State s = new State();
        for (int r = 0; r < ROWS; r++) {
            s.board[r] = new char[LEN[r]];
            for (int c = 0; c < LEN[r]; c++) {
                char v = '.';
                if (r <= 3) v = 'b';
                else if (r >= 13) v = 'r';
                s.board[r][c] = v;
            }
        }
        return s;
    }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < ROWS; r++) n.board[r] = s.board[r].clone();
        n.turn = s.turn; n.count = s.count;
        n.lfr = s.lfr; n.lfc = s.lfc;
        n.lpath = new ArrayList<int[]>();
        for (int[] p : s.lpath) n.lpath.add(new int[]{p[0], p[1]});
        n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }
    private static int idxOf(int r, int c) {
        if (r < 0 || r >= ROWS || c < 0 || c >= LEN[r]) return -1;
        return OFF[r] + c;
    }
    private static int[] coord(int idx) { return new int[]{ROW_OF[idx], COL_OF[idx]}; }
    private static char at(char[][] b, int idx) { return b[ROW_OF[idx]][COL_OF[idx]]; }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    /** 生成某枚棋子的全部着法：每个终点一条最短路径（含单步与连跳）。 */
    private static void pieceMoves(char[][] b, int start, List<int[]> outEnds, List<int[][]> outPaths) {
        // 单步：相邻空位
        for (int d = 0; d < 6; d++) {
            int n = NBR[start][d];
            if (n >= 0 && at(b, n) == '.') {
                outEnds.add(new int[]{n});
                outPaths.add(new int[][]{coord(n)});
            }
        }
        // 连跳 BFS
        boolean[] seen = new boolean[TOTAL];
        seen[start] = true;
        ArrayList<int[]> qEnd = new ArrayList<int[]>();
        ArrayList<int[][]> qPath = new ArrayList<int[][]>();
        for (int d = 0; d < 6; d++) {
            int n = NBR[start][d];
            if (n < 0 || at(b, n) == '.') continue;
            int m = NBR[n][d];
            if (m < 0 || seen[m] || at(b, m) != '.') continue;
            seen[m] = true;
            int[][] p = new int[][]{coord(m)};
            qEnd.add(new int[]{m});
            qPath.add(p);
        }
        for (int h = 0; h < qEnd.size(); h++) {
            int cur = qEnd.get(h)[0];
            int[][] path = qPath.get(h);
            outEnds.add(new int[]{cur});
            outPaths.add(path);
            for (int d = 0; d < 6; d++) {
                int n = NBR[cur][d];
                if (n < 0 || at(b, n) == '.') continue;
                int m = NBR[n][d];
                if (m < 0 || seen[m] || at(b, m) != '.') continue;
                seen[m] = true;
                int[][] np = new int[path.length + 1][];
                System.arraycopy(path, 0, np, 0, path.length);
                np[path.length] = coord(m);
                qEnd.add(new int[]{m});
                qPath.add(np);
            }
        }
    }

    private static List<Object[]> allMoves(char[][] b, char color) {
        List<Object[]> out = new ArrayList<Object[]>();
        for (int i = 0; i < TOTAL; i++) {
            if (at(b, i) != color) continue;
            List<int[]> ends = new ArrayList<int[]>();
            List<int[][]> paths = new ArrayList<int[][]>();
            pieceMoves(b, i, ends, paths);
            for (int k = 0; k < ends.size(); k++) out.add(new Object[]{Integer.valueOf(i), paths.get(k)});
        }
        return out;
    }

    private static Map<String, Object> moveMap(int fromIdx, int[][] path) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("from", coord(fromIdx));
        List<Object> list = new ArrayList<Object>();
        for (int[] p : path) list.add(p);
        m.put("path", list);
        return m;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        State s = (State) o;
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        if (s.over) return list;
        for (Object[] mv : allMoves(s.board, s.turn)) {
            list.add(moveMap(((Integer) mv[0]).intValue(), (int[][]) mv[1]));
        }
        return list;
    }

    /** 校验一步：返回目标格下标；非法返回 -1。单步只能作为最后一步，跳跃可连续。 */
    private static int applyPath(char[][] b, int fromIdx, int[][] path) {
        int cur = fromIdx;
        for (int i = 0; i < path.length; i++) {
            int tr = path[i][0], tc = path[i][1];
            int tid = idxOf(tr, tc);
            if (tid < 0 || at(b, tid) != '.') return -1;
            boolean ok = false;
            for (int d = 0; d < 6; d++) {
                int n = NBR[cur][d];
                if (n < 0) continue;
                if (n == tid && at(b, n) == '.') {
                    if (i != path.length - 1) return -1; // 单步后不能继续走
                    ok = true; break;
                }
                if (at(b, n) != '.') {
                    int m = NBR[n][d];
                    if (m == tid) { ok = true; break; }
                }
            }
            if (!ok) return -1;
            cur = tid;
        }
        return cur;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int[] from = rc(mv.get("from"));
        int start = idxOf(from[0], from[1]);
        if (start < 0) throw new GameException("起点无效");
        char piece = at(s.board, start);
        if (piece != s.turn) throw new GameException("还没轮到你");
        List<Object> pl = Json.asList(Json.asMap(mv).get("path"));
        if (pl.isEmpty()) throw new GameException("着法无效");
        int[][] path = new int[pl.size()][];
        for (int i = 0; i < pl.size(); i++) path[i] = rc(pl.get(i));
        int end = applyPath(s.board, start, path);
        if (end < 0) throw new GameException("这步走不了");
        State n = (State) copyState(s);
        n.board[from[0]][from[1]] = '.';
        n.board[path[path.length - 1][0]][path[path.length - 1][1]] = piece;
        n.count++;
        n.lfr = from[0]; n.lfc = from[1];
        n.lpath = new ArrayList<int[]>();
        for (int[] p : path) n.lpath.add(p);
        // 胜负：先手红方进入顶三角（0~3 行），后手黑方进入底三角（13~16 行）
        char me = s.turn, opp = other(me);
        int minR = me == 'r' ? 0 : 13, maxR = me == 'r' ? 3 : 16;
        int inGoal = 0, total = 0;
        for (int i = 0; i < TOTAL; i++) {
            if (at(n.board, i) != me) continue;
            total++;
            int r = ROW_OF[i];
            if (r >= minR && r <= maxR) inGoal++;
        }
        if (total == 10 && inGoal == 10) {
            n.over = true; n.winner = me; n.reason = "十子全部进入对面营地";
            return n;
        }
        boolean oppHas = false;
        for (int i = 0; i < TOTAL && !oppHas; i++) {
            if (at(n.board, i) != opp) continue;
            List<int[]> ends = new ArrayList<int[]>();
            List<int[][]> paths = new ArrayList<int[][]>();
            pieceMoves(n.board, i, ends, paths);
            if (!ends.isEmpty()) oppHas = true;
        }
        if (!oppHas) {
            n.over = true; n.winner = me; n.reason = "对方无子可走";
            return n;
        }
        n.turn = opp;
        return n;
    }

    // ---------- AI ----------
    private static int evalBoard(char[][] b, char p) {
        char o = other(p);
        int score = 0;
        for (int i = 0; i < TOTAL; i++) {
            char v = at(b, i);
            if (v == '.') continue;
            int d = v == 'r' ? DIST_TOP[i] : DIST_BOT[i];
            int inGoal = (v == 'r' && ROW_OF[i] <= 3) || (v == 'b' && ROW_OF[i] >= 13) ? 25 : 0;
            int val = 80 - d * 10 + inGoal;
            score += v == p ? val : -val;
        }
        return score;
    }

    private static class TimeUp extends RuntimeException {}

    private static void applyFast(char[][] b, int from, int[][] path) {
        char v = at(b, from);
        b[ROW_OF[from]][COL_OF[from]] = '.';
        int[] last = path[path.length - 1];
        b[last[0]][last[1]] = v;
    }

    private static char[][] copyBoard(char[][] b) {
        char[][] nb = new char[ROWS][];
        for (int r = 0; r < ROWS; r++) nb[r] = b[r].clone();
        return nb;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        char me = color.charAt(0), opp = other(me);
        List<Object[]> moves = allMoves(s.board, me);
        if (moves.isEmpty()) return null;
        if ("easy".equals(level)) {
            // 简单：按静态评估前 6 名随机
            List<Object[]> sorted = new ArrayList<Object[]>(moves);
            sorted.sort((x, y) -> scoreMove(s.board, me, y) - scoreMove(s.board, me, x));
            Object[] pick = sorted.get(rnd.nextInt(Math.min(6, sorted.size())));
            return moveMap(((Integer) pick[0]).intValue(), (int[][]) pick[1]);
        }
        int depth = "hard".equals(level) ? 2 : 1;
        long deadline = System.currentTimeMillis() + ("hard".equals(level) ? 900 : 300);
        // 先按静态分排序提高剪枝效果
        List<Object[]> sorted = new ArrayList<Object[]>(moves);
        sorted.sort((x, y) -> scoreMove(s.board, me, y) - scoreMove(s.board, me, x));
        Object[] best = null;
        int bestV = Integer.MIN_VALUE;
        boolean cut = false;
        for (Object[] mv : sorted) {
            if (System.currentTimeMillis() > deadline) break;
            int from = ((Integer) mv[0]).intValue();
            int[][] path = (int[][]) mv[1];
            char[][] nb = copyBoard(s.board);
            applyFast(nb, from, path);
            int v;
            if (depth <= 1) {
                v = evalBoard(nb, me);
            } else {
                // 对手最佳回击（一层）
                int worst = Integer.MAX_VALUE;
                for (Object[] om : allMoves(nb, opp)) {
                    if (System.currentTimeMillis() > deadline) { cut = true; break; }
                    char[][] nb2 = copyBoard(nb);
                    applyFast(nb2, ((Integer) om[0]).intValue(), (int[][]) om[1]);
                    int v2 = -evalBoard(nb2, opp);
                    if (v2 < worst) worst = v2;
                }
                v = cut && worst == Integer.MAX_VALUE ? evalBoard(nb, me) : worst;
            }
            if (v > bestV) { bestV = v; best = mv; }
            if (cut) break;
        }
        if (best == null) best = sorted.get(0);
        return moveMap(((Integer) best[0]).intValue(), (int[][]) best[1]);
    }

    private static int scoreMove(char[][] b, char me, Object[] mv) {
        int from = ((Integer) mv[0]).intValue();
        int[][] path = (int[][]) mv[1];
        char[][] nb = copyBoard(b);
        applyFast(nb, from, path);
        int s = evalBoard(nb, me);
        if (path.length > 1) s += 4; // 稍微偏好连跳
        return s;
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "normal");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        int[] from = rc(mv.get("from"));
        List<Object> pl = Json.asList(Json.asMap(mv).get("path"));
        if (from[0] < 0 || pl.isEmpty()) return "";
        int[] last = rc(pl.get(pl.size() - 1));
        String label = "(" + (from[1] + 1) + "," + (from[0] + 1) + ")→(" + (last[1] + 1) + "," + (last[0] + 1) + ")";
        if (pl.size() > 1) label += " · 连跳 " + pl.size() + " 步";
        return label;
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
        for (int r = 0; r < ROWS; r++) {
            if (r > 0) sb.append(',');
            sb.append('"').append(new String(s.board[r])).append('"');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"count\":").append(s.count);
        sb.append(",\"lastMove\":");
        if (s.lfr < 0) sb.append("null");
        else {
            sb.append("{\"from\":[").append(s.lfr).append(',').append(s.lfc).append("],\"path\":[");
            for (int i = 0; i < s.lpath.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append('[').append(s.lpath.get(i)[0]).append(',').append(s.lpath.get(i)[1]).append(']');
            }
            sb.append("]}");
        }
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
