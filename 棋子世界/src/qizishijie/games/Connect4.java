package qizishijie.games;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;

/** 四子棋（四连环）：7 列 × 6 行，红先黑后；选一列落子到最下方空位，横竖斜先连成四子者胜。 */
public class Connect4 extends Game {
    public static final int COLS = 7, ROWS = 6;
    private static final int[][] DIRS = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};
    private final Random rnd = new Random();

    public static class State {
        public int[][] board = new int[ROWS][COLS]; // 0 空 1 红 2 黑；第 0 行在最上面
        public char turn = 'r';
        public int count = 0;
        public int lastRow = -1, lastCol = -1;
        public char lastColor = 0;
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
    }

    @Override public String id() { return "connect4"; }
    @Override public String name() { return "四子棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() { return new State(); }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < ROWS; r++) n.board[r] = s.board[r].clone();
        n.turn = s.turn; n.count = s.count; n.lastRow = s.lastRow; n.lastCol = s.lastCol;
        n.lastColor = s.lastColor; n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static boolean in(int r, int c) { return r >= 0 && r < ROWS && c >= 0 && c < COLS; }
    private static int stone(char c) { return c == 'r' ? 1 : (c == 'b' ? 2 : 0); }
    private static char colorOf(int v) { return v == 1 ? 'r' : (v == 2 ? 'b' : 0); }
    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    /** 某列最下面可落子的行号，列满返回 -1。 */
    private static int dropRow(int[][] b, int col) {
        for (int r = ROWS - 1; r >= 0; r--) if (b[r][col] == 0) return r;
        return -1;
    }

    private static boolean winAt(int[][] b, int r, int c, int color) {
        for (int[] d : DIRS) {
            int n = 1;
            for (int k = 1; k < 4; k++) {
                int nr = r + d[0] * k, nc = c + d[1] * k;
                if (!in(nr, nc) || b[nr][nc] != color) break;
                n++;
            }
            for (int k = 1; k < 4; k++) {
                int nr = r - d[0] * k, nc = c - d[1] * k;
                if (!in(nr, nc) || b[nr][nc] != color) break;
                n++;
            }
            if (n >= 4) return true;
        }
        return false;
    }

    private List<Integer> legalCols(int[][] b) {
        List<Integer> out = new ArrayList<Integer>();
        for (int c = 0; c < COLS; c++) if (b[0][c] == 0) out.add(c);
        return out;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        // 前端点击列直接落子，服务端校验
        return new ArrayList<Map<String, Object>>();
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int col = num(mv, "col");
        if (col < 0 || col >= COLS) throw new GameException("列无效");
        int row = dropRow(s.board, col);
        if (row < 0) throw new GameException("这一列已经下满了");
        State n = (State) copyState(s);
        int color = stone(s.turn);
        n.board[row][col] = color;
        n.count++;
        n.lastRow = row; n.lastCol = col; n.lastColor = s.turn;
        if (winAt(n.board, row, col, color)) {
            n.over = true; n.winner = s.turn; n.reason = "四子连珠";
        } else if (n.count >= ROWS * COLS) {
            n.over = true; n.winner = 0; n.reason = "棋盘已满，和棋";
        } else {
            n.turn = other(s.turn);
        }
        return n;
    }

    // ---------- AI ----------
    /** 从 me 视角评估整盘。 */
    private static int evaluate(int[][] b, int me) {
        int opp = me == 1 ? 2 : 1;
        int score = 0;
        // 所有四格窗口：横、竖、两斜
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                for (int[] d : DIRS) {
                    int er = r + d[0] * 3, ec = c + d[1] * 3;
                    if (!in(er, ec)) continue;
                    int mine = 0, theirs = 0;
                    for (int k = 0; k < 4; k++) {
                        int v = b[r + d[0] * k][c + d[1] * k];
                        if (v == me) mine++; else if (v == opp) theirs++;
                    }
                    if (mine > 0 && theirs > 0) continue;
                    if (mine == 4) return 1000000;
                    if (theirs == 4) return -1000000;
                    score += (mine == 3 ? 100 : mine == 2 ? 10 : mine == 1 ? 1 : 0)
                           - (theirs == 3 ? 140 : theirs == 2 ? 12 : theirs == 1 ? 1 : 0);
                }
            }
        }
        // 中心列偏好
        for (int r = 0; r < ROWS; r++) {
            int v = b[r][3];
            if (v == me) score += 6; else if (v == opp) score -= 6;
        }
        return score;
    }

    private static class TimeUp extends RuntimeException {}

    private int[] bestCol = null;

    private int negamax(int[][] b, int p, int depth, int alpha, int beta, long deadline) {
        int opp = p == 1 ? 2 : 1;
        List<Integer> cols = new ArrayList<Integer>();
        for (int c : new int[]{3, 2, 4, 1, 5, 0, 6}) if (b[0][c] == 0) cols.add(c);
        if (cols.isEmpty()) return 0;
        if (depth <= 0) return evaluate(b, p);
        int best = Integer.MIN_VALUE;
        for (int c : cols) {
            if (System.currentTimeMillis() > deadline) throw new TimeUp();
            int r = dropRow(b, c);
            b[r][c] = p;
            boolean win = winAt(b, r, c, p);
            int v;
            if (win) v = 900000 + depth * 1000;
            else {
                int full = 0;
                for (int cc = 0; cc < COLS; cc++) if (b[0][cc] != 0) full++;
                if (full >= ROWS * COLS) v = 0;
                else v = -negamax(b, opp, depth - 1, -beta, -alpha, deadline);
            }
            b[r][c] = 0;
            if (v > best) best = v;
            if (best > alpha) alpha = best;
            if (alpha >= beta) break;
        }
        return best;
    }

    /** 根节点：返回本轮最优列对应的评分（以 p 视角）。 */
    private int rootScore(int[][] b, int p, int depth, long deadline) {
        int opp = p == 1 ? 2 : 1;
        int best = Integer.MIN_VALUE;
        int bestColLocal = -1;
        List<Integer> cols = new ArrayList<Integer>();
        for (int c : new int[]{3, 2, 4, 1, 5, 0, 6}) if (b[0][c] == 0) cols.add(c);
        if (cols.isEmpty()) { bestCol = null; return 0; }
        for (int c : cols) {
            if (System.currentTimeMillis() > deadline) throw new TimeUp();
            int r = dropRow(b, c);
            b[r][c] = p;
            int v;
            if (winAt(b, r, c, p)) v = 900000 + depth * 1000;
            else v = -negamax(b, opp, depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, deadline);
            b[r][c] = 0;
            if (v > best) { best = v; bestColLocal = c; }
        }
        bestCol = bestColLocal < 0 ? null : new int[]{bestColLocal};
        return best;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        int me = stone(color.charAt(0));
        int[][] b = new int[ROWS][];
        for (int r = 0; r < ROWS; r++) b[r] = s.board[r].clone();
        List<Integer> cols = legalCols(b);
        if (cols.isEmpty()) return null;
        // 立即可胜或必须封堵时直接选
        for (int c : cols) {
            int r = dropRow(b, c);
            b[r][c] = me;
            boolean w = winAt(b, r, c, me);
            b[r][c] = 0;
            if (w) return colMove(c);
        }
        int depth = "easy".equals(level) ? 1 : ("hard".equals(level) ? 6 : 4);
        long deadline = System.currentTimeMillis() + ("hard".equals(level) ? 900 : 320);
        int chosen = -1;
        try {
            rootScore(b, me, depth, deadline);
            if (bestCol != null) chosen = bestCol[0];
        } catch (TimeUp e) {
            chosen = -1;
        }
        if (chosen < 0) {
            // 兜底：选评估最高的列（中心优先）
            int bestV = Integer.MIN_VALUE;
            for (int c : cols) {
                int r = dropRow(b, c);
                b[r][c] = me;
                int v = evaluate(b, me) + (3 - Math.abs(3 - c)) * 4;
                b[r][c] = 0;
                if (v > bestV) { bestV = v; chosen = c; }
            }
        }
        if ("easy".equals(level) && rnd.nextInt(100) < 35) chosen = cols.get(rnd.nextInt(cols.size()));
        return colMove(chosen);
    }

    private static Map<String, Object> colMove(int col) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("col", col);
        return m;
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "normal");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        int col = num(mv, "col");
        if (col < 0) return "";
        return "第 " + (col + 1) + " 列（" + (char) ('A' + col) + "）";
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
            sb.append('[');
            for (int c = 0; c < COLS; c++) { if (c > 0) sb.append(','); sb.append(s.board[r][c]); }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"count\":").append(s.count);
        sb.append(",\"lastMove\":");
        if (s.lastCol < 0) sb.append("null");
        else sb.append("{\"x\":").append(s.lastCol).append(",\"y\":").append(s.lastRow).append(",\"color\":\"").append(s.lastColor).append("\"}");
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
