package qizishijie.games;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;

/**
 * 播棋（宝石棋 / Kalah 样式）：两行各 6 个坑，每坑开局 4 颗，两侧各有一个计分仓。
 * 红方在下行，黑方在上行，红先。轮到方选自己一行的非空坑，拿起全部石子沿环形依次播撒
 * （经过自己的仓时落一颗，跳过对方仓）。最后一颗落在自己仓里可再走一步；
 * 最后一颗落在自己一行的空坑、且正对面坑里有石子时，把该颗与对面一坑全部收进自己仓。
 * 一方一行的坑全空时对局结束，剩余石子归各自仓，仓中石子多者胜。
 */
public class Mancala extends Game {
    public static final int PITS = 6, STONES = 4;
    private final Random rnd = new Random();

    public static class State {
        /** pits[0]=黑方（上行），pits[1]=红方（下行）。 */
        public int[][] pits = new int[2][PITS];
        public int storeR = 0, storeB = 0;
        public char turn = 'r';
        public int lastRow = -1, lastCol = -1;
        public char lastColor = 0;
        public boolean capture = false; // 上一步是否发生收子
        public boolean over = false;
        public char winner = 0;
        public String reason = null;

        public State() {
            for (int row = 0; row < 2; row++)
                for (int c = 0; c < PITS; c++) pits[row][c] = STONES;
        }
    }

    @Override public String id() { return "mancala"; }
    @Override public String name() { return "播棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() { return new State(); }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < 2; r++) n.pits[r] = s.pits[r].clone();
        n.storeR = s.storeR; n.storeB = s.storeB; n.turn = s.turn;
        n.lastRow = s.lastRow; n.lastCol = s.lastCol; n.lastColor = s.lastColor;
        n.capture = s.capture;
        n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }
    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    /** 回合方所在的行：红=1（下），黑=0（上）。 */
    public static int rowOf(char color) { return color == 'r' ? 1 : 0; }

    private static int rowSum(State s, int row) {
        int t = 0;
        for (int c = 0; c < PITS; c++) t += s.pits[row][c];
        return t;
    }

    /** 在自己一行的坑中取石子并播撒（不含回合切换与终局判定）。 */
    private static void sow(State n, char color, int col) {
        int row = rowOf(color);
        int stones = n.pits[row][col];
        n.pits[row][col] = 0;
        // 环形 13 个落点：0..5 本行（红 0..5 对应列 0..5；黑 0..5 对应列 5..0），6 自己的仓，7..12 对方行
        int pos = color == 'r' ? col : (5 - col);
        int last = pos;
        while (stones > 0) {
            pos = (pos + 1) % 13;
            if (pos <= 5) {
                int c = color == 'r' ? pos : (5 - pos);
                n.pits[row][c]++;
            } else if (pos == 6) {
                if (color == 'r') n.storeR++; else n.storeB++;
            } else {
                int c = color == 'r' ? (12 - pos) : (pos - 7);
                n.pits[1 - row][c]++;
            }
            stones--;
            last = pos;
        }
        // 最后一颗：落在自己一行的空坑（原为空，播完后恰为 1）→ 收子
        if (last <= 5) {
            int c = color == 'r' ? last : (5 - last);
            int opp = 1 - row;
            if (n.pits[row][c] == 1 && n.pits[opp][c] > 0) {
                int take = n.pits[opp][c] + 1;
                if (color == 'r') n.storeR += take; else n.storeB += take;
                n.pits[row][c] = 0;
                n.pits[opp][c] = 0;
                n.capture = true;
            }
        }
        n.lastRow = row; n.lastCol = col; n.lastColor = color;
        boolean extra = last == 6;
        n.turn = extra ? color : other(color);
        // 终局：任一方一行全空 → 清盘结算
        if (rowSum(n, 0) == 0 || rowSum(n, 1) == 0) {
            for (int c = 0; c < PITS; c++) {
                n.storeR += n.pits[1][c]; n.pits[1][c] = 0;
                n.storeB += n.pits[0][c]; n.pits[0][c] = 0;
            }
            n.over = true;
            if (n.storeR > n.storeB) { n.winner = 'r'; n.reason = "坑已清空，红 " + n.storeR + " : " + n.storeB + " 黑"; }
            else if (n.storeB > n.storeR) { n.winner = 'b'; n.reason = "坑已清空，黑 " + n.storeB + " : " + n.storeR + " 红"; }
            else { n.winner = 0; n.reason = "坑已清空，" + n.storeR + " : " + n.storeB + " 和棋"; }
        }
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        // 前端点自己一行的坑，服务端校验
        return new ArrayList<Map<String, Object>>();
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int x = num(mv, "x"), y = num(mv, "y");
        int row = rowOf(s.turn);
        if (y != row) throw new GameException("只能选自己一行的坑");
        if (x < 0 || x >= PITS) throw new GameException("坑位无效");
        if (s.pits[row][x] <= 0) throw new GameException("这个坑是空的");
        State n = (State) copyState(s);
        n.capture = false;
        sow(n, s.turn, x);
        return n;
    }

    // ---------- AI ----------
    private static int evalFor(State s, char me) {
        // 以 me 视角：仓差 + 自己坑内石子略占优
        int mine = me == 'r' ? s.storeR : s.storeB;
        int theirs = me == 'r' ? s.storeB : s.storeR;
        int myRow = rowOf(me);
        int stones = 0;
        for (int c = 0; c < PITS; c++) stones += s.pits[myRow][c] - s.pits[1 - myRow][c];
        return (mine - theirs) * 10 + stones;
    }

    /** negamax：返回以 p 视角的分值。 */
    private int search(State s, char p, int depth, int alpha, int beta) {
        if (s.over) {
            if (s.winner == 0) return 0;
            return s.winner == p ? 100000 + depth : -100000 - depth;
        }
        if (depth <= 0) return evalFor(s, p);
        int row = rowOf(p);
        int best = Integer.MIN_VALUE;
        // 启发式顺序：先试能连走 / 能收子的坑
        int[] order = new int[PITS];
        int cnt = 0;
        for (int c = 0; c < PITS; c++) if (s.pits[row][c] > 0) order[cnt++] = c;
        for (int i = 0; i < cnt; i++) {
            for (int j = i + 1; j < cnt; j++) {
                if (s.pits[row][order[j]] > s.pits[row][order[i]]) {
                    int t = order[i]; order[i] = order[j]; order[j] = t;
                }
            }
        }
        for (int i = 0; i < cnt; i++) {
            State n = (State) copyState(s);
            sow(n, p, order[i]);
            int v = n.turn == p ? search(n, p, depth - 1, alpha, beta)
                                : -search(n, other(p), depth - 1, -beta, -alpha);
            if (v > best) best = v;
            if (best > alpha) alpha = best;
            if (alpha >= beta) break;
        }
        return best == Integer.MIN_VALUE ? 0 : best;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        char me = color.charAt(0);
        int row = rowOf(me);
        List<Integer> cols = new ArrayList<Integer>();
        for (int c = 0; c < PITS; c++) if (s.pits[row][c] > 0) cols.add(c);
        if (cols.isEmpty()) return null;
        if ("easy".equals(level)) {
            int c = cols.get(rnd.nextInt(cols.size()));
            return pitMove(c, row);
        }
        int depth = "hard".equals(level) ? 8 : 4;
        int bestC = -1, bestV = Integer.MIN_VALUE;
        for (int c : cols) {
            State n = (State) copyState(s);
            sow(n, me, c);
            int v = n.turn == me ? search(n, me, depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE)
                                 : -search(n, other(me), depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
            if (v > bestV) { bestV = v; bestC = c; }
        }
        if ("normal".equals(level) && rnd.nextInt(100) < 20) bestC = cols.get(rnd.nextInt(cols.size()));
        return pitMove(bestC, row);
    }

    private static Map<String, Object> pitMove(int col, int row) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("x", col); m.put("y", row);
        return m;
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "hard");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        int x = num(mv, "x"), y = num(mv, "y");
        if (x < 0) return "";
        State s = (State) o;
        return colorLabel(String.valueOf(s.turn)) + "播 第 " + (x + 1) + " 坑（" + s.pits[rowOf(s.turn)][x] + " 颗）";
    }

    @Override public Object forceEnd(Object o, String winner, String reason) {
        State n = (State) copyState(o);
        n.over = true; n.winner = winner == null ? 0 : winner.charAt(0); n.reason = reason;
        return n;
    }

    @Override public String stateJson(Object o) {
        State s = (State) o;
        StringBuilder sb = new StringBuilder();
        // board：上行（黑）在上、下行（红）在下；值 = 石子数 0..N
        sb.append("{\"board\":[");
        for (int r = 0; r < 2; r++) {
            if (r > 0) sb.append(',');
            sb.append('[');
            for (int c = 0; c < PITS; c++) { if (c > 0) sb.append(','); sb.append(s.pits[r][c]); }
            sb.append(']');
        }
        sb.append("],\"store\":{\"r\":").append(s.storeR).append(",\"b\":").append(s.storeB).append('}');
        sb.append(",\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"lastMove\":");
        if (s.lastCol < 0) sb.append("null");
        else sb.append("{\"x\":").append(s.lastCol).append(",\"y\":").append(s.lastRow).append(",\"color\":\"").append(s.lastColor).append("\"}");
        sb.append(",\"capture\":").append(s.capture);
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
