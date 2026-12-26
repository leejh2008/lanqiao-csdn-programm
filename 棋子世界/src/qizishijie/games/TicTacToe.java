package qizishijie.games;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;

/** 井字棋：3×3，红先黑后；横、竖、斜先连成三子者胜，下满和棋。 */
public class TicTacToe extends Game {
    public static final int N = 3;
    private static final int[][] LINES = {
        {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
        {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
        {0, 4, 8}, {2, 4, 6}
    };
    private final Random rnd = new Random();

    public static class State {
        public int[][] board = new int[N][N]; // 0 空 1 红 2 黑
        public char turn = 'r';
        public int count = 0;
        public int lastRow = -1, lastCol = -1;
        public char lastColor = 0;
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
    }

    @Override public String id() { return "tictactoe"; }
    @Override public String name() { return "井字棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() { return new State(); }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < N; r++) n.board[r] = s.board[r].clone();
        n.turn = s.turn; n.count = s.count; n.lastRow = s.lastRow; n.lastCol = s.lastCol;
        n.lastColor = s.lastColor; n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static int stone(char c) { return c == 'r' ? 1 : (c == 'b' ? 2 : 0); }
    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static int[] lineOfWin(int[][] b, int color) {
        int[] flat = new int[9];
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) flat[r * N + c] = b[r][c];
        for (int[] ln : LINES) {
            if (flat[ln[0]] == color && flat[ln[1]] == color && flat[ln[2]] == color) return ln;
        }
        return null;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        // 前端点空位落子，服务端校验
        return new ArrayList<Map<String, Object>>();
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int x = num(mv, "x"), y = num(mv, "y");
        if (x < 0 || x >= N || y < 0 || y >= N) throw new GameException("落点无效");
        if (s.board[y][x] != 0) throw new GameException("这里已经有棋子了");
        State n = (State) copyState(s);
        n.board[y][x] = stone(s.turn);
        n.count++;
        n.lastRow = y; n.lastCol = x; n.lastColor = s.turn;
        if (lineOfWin(n.board, stone(s.turn)) != null) {
            n.over = true; n.winner = s.turn; n.reason = "三子连珠";
        } else if (n.count >= N * N) {
            n.over = true; n.winner = 0; n.reason = "棋盘已满，和棋";
        } else {
            n.turn = other(s.turn);
        }
        return n;
    }

    // ---------- AI ----------
    /** 以 me 视角评估终局或局面：三子连珠极大，双威胁加分。 */
    private static int evaluate(int[][] b, int me) {
        int opp = me == 1 ? 2 : 1;
        int score = 0;
        for (int[] ln : LINES) {
            int a = 0, o = 0;
            for (int i = 0; i < 3; i++) {
                int v = b[ln[i] / N][ln[i] % N];
                if (v == me) a++; else if (v == opp) o++;
            }
            if (o == 0 && a == 3) return 100000;
            if (a == 0 && o == 3) return -100000;
            if (o == 0) score += a == 2 ? 12 : (a == 1 ? 2 : 0);
            if (a == 0) score -= o == 2 ? 14 : (o == 1 ? 2 : 0);
        }
        return score;
    }

    private int minimax(int[][] b, int p, int depth) {
        int opp = p == 1 ? 2 : 1;
        int[] win = lineOfWin(b, p);
        if (win != null) return 90000 - depth;
        int[] lose = lineOfWin(b, opp);
        if (lose != null) return -90000 + depth;
        int free = 0;
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) if (b[r][c] == 0) free++;
        if (free == 0 || depth <= 0) return evaluate(b, p);
        int best = Integer.MIN_VALUE;
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) {
            if (b[r][c] != 0) continue;
            b[r][c] = p;
            int v = -minimax(b, opp, depth - 1);
            b[r][c] = 0;
            if (v > best) best = v;
        }
        return best;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        List<int[]> free = new ArrayList<int[]>();
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) if (s.board[r][c] == 0) free.add(new int[]{r, c});
        if (free.isEmpty()) return null;
        if ("easy".equals(level)) {
            int[] p = free.get(rnd.nextInt(free.size()));
            return pt(p[1], p[0]);
        }
        int me = stone(color.charAt(0));
        int opp = me == 1 ? 2 : 1;
        int[][] b = new int[N][];
        for (int r = 0; r < N; r++) b[r] = s.board[r].clone();
        // normal 有概率随手一步
        if ("normal".equals(level) && rnd.nextInt(100) < 25) {
            int[] p = free.get(rnd.nextInt(free.size()));
            return pt(p[1], p[0]);
        }
        int best = Integer.MIN_VALUE, bestR = free.get(0)[0], bestC = free.get(0)[1];
        for (int[] p : free) {
            b[p[0]][p[1]] = me;
            int v = -minimax(b, opp, N * N - s.count - 1);
            b[p[0]][p[1]] = 0;
            if (v > best || (v == best && rnd.nextBoolean())) { best = v; bestR = p[0]; bestC = p[1]; }
        }
        return pt(bestC, bestR);
    }

    private static Map<String, Object> pt(int x, int y) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("x", x); m.put("y", y);
        return m;
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "hard");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        int x = num(mv, "x"), y = num(mv, "y");
        if (x < 0) return "";
        State s = (State) o;
        return colorLabel(String.valueOf(s.turn)) + "落子 第 " + (y + 1) + " 行 第 " + (x + 1) + " 列";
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
        if (s.lastCol < 0) sb.append("null");
        else sb.append("{\"x\":").append(s.lastCol).append(",\"y\":").append(s.lastRow).append(",\"color\":\"").append(s.lastColor).append("\"}");
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
