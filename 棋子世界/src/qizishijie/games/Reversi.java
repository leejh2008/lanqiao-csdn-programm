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

/** 黑白棋（奥赛罗）：8×8，黑先；夹住的对方棋子翻面，无子可下自动跳过，双方都无子可下时子多者胜。 */
public class Reversi extends Game {
    public static final int N = 8;
    private static final int[][] DIRS = {{-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}};
    private static final int[][] WEIGHT = {
        {120, -20, 20, 5, 5, 20, -20, 120},
        {-20, -40, -5, -5, -5, -5, -40, -20},
        {20, -5, 15, 3, 3, 15, -5, 20},
        {5, -5, 3, 3, 3, 3, -5, 5},
        {5, -5, 3, 3, 3, 3, -5, 5},
        {20, -5, 15, 3, 3, 15, -5, 20},
        {-20, -40, -5, -5, -5, -5, -40, -20},
        {120, -20, 20, 5, 5, 20, -20, 120},
    };
    private final Random rnd = new Random();

    public static class State {
        public int[][] board = new int[N][N]; // 0 空 1 黑 2 白
        public char turn = 'b';
        public int count = 0;
        public int lastX = -1, lastY = -1;
        public char lastColor = 0;
        public String skipped = null; // 上一步后哪一方无子可下被跳过
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
    }

    @Override public String id() { return "reversi"; }
    @Override public String name() { return "黑白棋"; }
    @Override public String firstColor() { return "b"; }
    @Override public String secondColor() { return "w"; }

    @Override public Object createState() {
        State s = new State();
        s.board[3][3] = 2; s.board[3][4] = 1;
        s.board[4][3] = 1; s.board[4][4] = 2;
        return s;
    }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < N; r++) n.board[r] = s.board[r].clone();
        n.turn = s.turn; n.count = s.count; n.lastX = s.lastX; n.lastY = s.lastY;
        n.lastColor = s.lastColor; n.skipped = s.skipped;
        n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static boolean in(int r, int c) { return r >= 0 && r < N && c >= 0 && c < N; }
    private static int stone(char c) { return c == 'b' ? 1 : (c == 'w' ? 2 : 0); }
    private static char colorOf(int v) { return v == 1 ? 'b' : (v == 2 ? 'w' : 0); }
    private static char other(char c) { return c == 'b' ? 'w' : 'b'; }

    /** 在 (r,c) 落 color 子能夹住并翻转的对方棋子位置；空列表表示不能下。 */
    private static List<int[]> flips(int[][] b, int r, int c, int color) {
        List<int[]> out = new ArrayList<int[]>();
        if (b[r][c] != 0) return out;
        int opp = color == 1 ? 2 : 1;
        for (int[] d : DIRS) {
            List<int[]> line = new ArrayList<int[]>();
            int nr = r + d[0], nc = c + d[1];
            while (in(nr, nc) && b[nr][nc] == opp) {
                line.add(new int[]{nr, nc});
                nr += d[0]; nc += d[1];
            }
            if (!line.isEmpty() && in(nr, nc) && b[nr][nc] == color) out.addAll(line);
        }
        return out;
    }

    private static List<int[]> legalPoints(int[][] b, int color) {
        List<int[]> out = new ArrayList<int[]>();
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                if (b[r][c] == 0 && !flips(b, r, c, color).isEmpty()) out.add(new int[]{r, c});
            }
        }
        return out;
    }

    private static void place(int[][] b, int r, int c, int color, List<int[]> fl) {
        b[r][c] = color;
        for (int[] p : fl) b[p[0]][p[1]] = color;
    }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        // 黑白棋由前端点击空位落子、服务端校验，不向前端下发整张表
        return new ArrayList<Map<String, Object>>();
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int x = num(mv, "x"), y = num(mv, "y");
        if (!in(y, x)) throw new GameException("落点无效");
        int color = stone(s.turn);
        if (s.board[y][x] != 0) throw new GameException("这里已经有棋子了");
        List<int[]> fl = flips(s.board, y, x, color);
        if (fl.isEmpty()) throw new GameException("必须夹住至少一枚对方棋子才能落子");
        State n = (State) copyState(s);
        place(n.board, y, x, color, fl);
        n.count++;
        n.lastX = x; n.lastY = y; n.lastColor = s.turn;
        char next = other(s.turn);
        n.skipped = null;
        boolean nextHas = !legalPoints(n.board, stone(next)).isEmpty();
        boolean curHas = !legalPoints(n.board, color).isEmpty();
        if (!nextHas && curHas) {
            // 对方无子可下，自动跳过，仍由本方继续
            n.skipped = String.valueOf(next);
            n.turn = s.turn;
        } else if (!nextHas) {
            n.over = true;
            int[] cnt = countStones(n.board);
            if (cnt[0] > cnt[1]) { n.winner = 'b'; n.reason = "双方都无子可下，黑 " + cnt[0] + " : " + cnt[1] + " 白"; }
            else if (cnt[1] > cnt[0]) { n.winner = 'w'; n.reason = "双方都无子可下，白 " + cnt[1] + " : " + cnt[0] + " 黑"; }
            else { n.winner = 0; n.reason = "双方都无子可下，" + cnt[0] + " : " + cnt[1] + " 和棋"; }
        } else {
            n.turn = next;
        }
        return n;
    }

    private static int[] countStones(int[][] b) {
        int b1 = 0, w = 0;
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) {
            if (b[r][c] == 1) b1++; else if (b[r][c] == 2) w++;
        }
        return new int[]{b1, w};
    }

    // ---------- AI ----------
    private int eval(int[][] b, int me) {
        int opp = me == 1 ? 2 : 1;
        int score = 0;
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) {
            if (b[r][c] == me) score += WEIGHT[r][c];
            else if (b[r][c] == opp) score -= WEIGHT[r][c];
        }
        score += (legalPoints(b, me).size() - legalPoints(b, opp).size()) * 8;
        int[] cnt = countStones(b);
        int mine = me == 1 ? cnt[0] : cnt[1], theirs = me == 1 ? cnt[1] : cnt[0];
        score += (mine - theirs) * 2;
        return score;
    }

    private static class TimeUp extends RuntimeException {}

    private int[][] after(int[][] b, int r, int c, int color) {
        int[][] nb = new int[N][N];
        for (int i = 0; i < N; i++) nb[i] = b[i].clone();
        place(nb, r, c, color, flips(nb, r, c, color));
        return nb;
    }

    /** 当前轮到 p 行棋，返回对 p 的评分（正数对 p 有利）。 */
    private int search(int[][] b, int p, int depth, long deadline) {
        int opp = p == 1 ? 2 : 1;
        List<int[]> pts = legalPoints(b, p);
        if (pts.isEmpty()) {
            if (legalPoints(b, opp).isEmpty()) {
                int[] cnt = countStones(b);
                int mine = p == 1 ? cnt[0] : cnt[1], theirs = p == 1 ? cnt[1] : cnt[0];
                return (mine - theirs) * 10000;
            }
            return -search(b, opp, depth, deadline);
        }
        if (depth <= 0) return eval(b, p);
        int best = Integer.MIN_VALUE;
        for (int[] pt : pts) {
            if (System.currentTimeMillis() > deadline) throw new TimeUp();
            int v = -search(after(b, pt[0], pt[1], p), opp, depth - 1, deadline);
            if (v > best) best = v;
        }
        return best;
    }

    private int pickBest(int[][] b, int me, int depth, long deadline) {
        int opp = me == 1 ? 2 : 1;
        List<int[]> pts = legalPoints(b, me);
        int best = -1, bestV = Integer.MIN_VALUE;
        for (int[] pt : pts) {
            if (System.currentTimeMillis() > deadline) throw new TimeUp();
            int v = -search(after(b, pt[0], pt[1], me), opp, depth - 1, deadline);
            if (v > bestV) { bestV = v; best = pt[0] * N + pt[1]; }
        }
        return best;
    }

    private Map<String, Object> pt(int x, int y) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("x", x); m.put("y", y);
        return m;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        int me = stone(color.charAt(0));
        List<int[]> pts = legalPoints(s.board, me);
        if (pts.isEmpty()) return null;
        if ("easy".equals(level)) {
            // 简单：看权重 + 翻子数，前 4 名里随机
            List<int[]> sorted = new ArrayList<int[]>(pts);
            sorted.sort((a, b) -> (WEIGHT[b[0]][b[1]] + flips(s.board, b[0], b[1], me).size() * 3)
                    - (WEIGHT[a[0]][a[1]] + flips(s.board, a[0], a[1], me).size() * 3));
            int[] p = sorted.get(rnd.nextInt(Math.min(4, sorted.size())));
            return pt(p[1], p[0]);
        }
        int depth = "hard".equals(level) ? 4 : 2;
        long deadline = System.currentTimeMillis() + ("hard".equals(level) ? 900 : 260);
        int best = -1;
        try {
            best = pickBest(s.board, me, depth, deadline);
        } catch (TimeUp e) {
            best = -1;
        }
        if (best < 0) {
            int bestV = Integer.MIN_VALUE;
            for (int[] p : pts) {
                int v = WEIGHT[p[0]][p[1]] + flips(s.board, p[0], p[1], me).size() * 2;
                if (v > bestV) { bestV = v; best = p[0] * N + p[1]; }
            }
        }
        return pt(best % N, best / N);
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "normal");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        State s = (State) o;
        int x = num(mv, "x"), y = num(mv, "y");
        if (x < 0 || y < 0) return "";
        String label = "" + (char) ('A' + x) + (y + 1);
        if (s.skipped != null) label += "（" + colorLabel(String.valueOf(s.skipped)) + "无子可下，跳过）";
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
        for (int r = 0; r < N; r++) {
            if (r > 0) sb.append(',');
            sb.append('[');
            for (int c = 0; c < N; c++) { if (c > 0) sb.append(','); sb.append(s.board[r][c]); }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"count\":").append(s.count);
        sb.append(",\"lastMove\":");
        if (s.lastX < 0) sb.append("null");
        else sb.append("{\"x\":").append(s.lastX).append(",\"y\":").append(s.lastY).append(",\"color\":\"").append(s.lastColor).append("\"}");
        sb.append(",\"skipped\":").append(s.skipped == null ? "null" : "\"" + s.skipped + "\"");
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
