package qizishijie.games;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;

/**
 * 斗兽棋：7 列 × 9 行，红先黑后。
 * 八兽由强到弱：象 8 > 狮 7 > 虎 6 > 豹 5 > 狼 4 > 狗 3 > 猫 2 > 鼠 1；大吃小、同级可互吃，鼠可吃象、象不能吃鼠。
 * 狮虎可横竖跳河（河中有鼠阻挡），只有鼠能下水；水中鼠只能被水中鼠吃、也不能吃岸上棋子。
 * 走进对方陷阱等级视为 0，可被任意对方棋子吃；己方不能进己方兽穴；进入对方兽穴、吃光对方或无子可动即胜。
 */
public class DouShouQi extends Game {
    public static final int ROWS = 9, COLS = 7;
    private static final int[][] DIRS = {{-1, 0}, {0, -1}, {0, 1}, {1, 0}};
    private static final String[] NAMES = {"", "鼠", "猫", "狗", "狼", "豹", "虎", "狮", "象"};
    private static final int[] VALUES = {0, 24, 30, 42, 52, 62, 80, 92, 108};
    private static final int DRAW_IDLE = 120; // 连续 60 回合（120 半回合）无吃子判和
    private final Random rnd = new Random();

    public static class State {
        public String[][] board = new String[ROWS][COLS]; // null 或 "r8" / "b8"（首位颜色，末位等级 1..8）
        public char turn = 'r';
        public int idle = 0;
        public int count = 0;
        public int lfr = -1, lfc = -1, ltr = -1, ltc = -1;
        public String lpiece = null, lcap = null;
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
    }

    @Override public String id() { return "doushouqi"; }
    @Override public String name() { return "斗兽棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() {
        State s = new State();
        // 红方在下（先手）
        s.board[6][0] = "r8"; // 象
        s.board[8][6] = "r7"; // 狮
        s.board[8][0] = "r6"; // 虎
        s.board[6][4] = "r5"; // 豹
        s.board[6][2] = "r4"; // 狼
        s.board[7][5] = "r3"; // 狗
        s.board[7][1] = "r2"; // 猫
        s.board[6][6] = "r1"; // 鼠
        // 黑方在上，中心对称
        s.board[2][6] = "b8";
        s.board[0][0] = "b7";
        s.board[0][6] = "b6";
        s.board[2][2] = "b5";
        s.board[2][4] = "b4";
        s.board[1][1] = "b3";
        s.board[1][5] = "b2";
        s.board[2][0] = "b1";
        return s;
    }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < ROWS; r++) n.board[r] = s.board[r].clone();
        n.turn = s.turn; n.idle = s.idle; n.count = s.count;
        n.lfr = s.lfr; n.lfc = s.lfc; n.ltr = s.ltr; n.ltc = s.ltc;
        n.lpiece = s.lpiece; n.lcap = s.lcap;
        n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static boolean in(int r, int c) { return r >= 0 && r < ROWS && c >= 0 && c < COLS; }
    private static int rank(String p) { return p.charAt(1) - '0'; }
    private static char colorOf(String p) { return p.charAt(0); }
    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }

    /** 河：第 4~6 行（0 基 3~5）的第 2~3 列与第 5~6 列（0 基 1~2、4~5）。 */
    private static boolean isWater(int r, int c) {
        return r >= 3 && r <= 5 && ((c >= 1 && c <= 2) || (c >= 4 && c <= 5));
    }
    /** 兽穴归属：红 (8,3)，黑 (0,3)。 */
    private static char denOwner(int r, int c) {
        if (r == 8 && c == 3) return 'r';
        if (r == 0 && c == 3) return 'b';
        return 0;
    }
    /** 陷阱归属：红方 (8,2)(8,4)(7,3)，黑方 (0,2)(0,4)(1,3)。 */
    private static char trapOwner(int r, int c) {
        if ((r == 8 && (c == 2 || c == 4)) || (r == 7 && c == 3)) return 'r';
        if ((r == 0 && (c == 2 || c == 4)) || (r == 1 && c == 3)) return 'b';
        return 0;
    }
    private static boolean ownDen(int r, int c, char color) {
        return (color == 'r' && r == 8 && c == 3) || (color == 'b' && r == 0 && c == 3);
    }

    /** 从 (fr,fc) 的棋子能否吃掉 (tr,tc) 的敌子（起点与终点都可相邻，也可为跳河后的对岸）。 */
    private static boolean canEat(String[][] b, int fr, int fc, int tr, int tc) {
        String at = b[fr][fc], tg = b[tr][tc];
        if (at == null || tg == null) return false;
        char ac = colorOf(at);
        if (colorOf(tg) == ac) return false;
        int ar = rank(at), trk = rank(tg);
        boolean aw = isWater(fr, fc), tw = isWater(tr, tc);
        if (tw) {
            // 水里的鼠只能被水里的鼠吃
            return aw && ar == 1 && trk == 1;
        }
        if (aw) return false; // 水里的鼠不能吃岸上的棋子
        if (trapOwner(fr, fc) == other(ac)) return false; // 站在对方陷阱里，失去战斗力
        if (trapOwner(tr, tc) == ac) return true;          // 目标站在己方陷阱，任意可吃
        if (ar == 1 && trk == 8) return true;              // 鼠吃象
        if (ar == 8 && trk == 1) return false;             // 象不能吃鼠
        return trk <= ar;
    }

    /** 某枚棋子的全部合法目标格（普通一步 + 狮虎跳河）。 */
    private static List<int[]> movesFrom(String[][] b, char color, int r, int c) {
        List<int[]> out = new ArrayList<int[]>();
        String p = b[r][c];
        if (p == null || colorOf(p) != color) return out;
        int lv = rank(p);
        for (int[] d : DIRS) {
            int nr = r + d[0], nc = c + d[1];
            if (!in(nr, nc) || ownDen(nr, nc, color)) continue;
            String t = b[nr][nc];
            if (t == null) {
                if (isWater(nr, nc) && lv != 1) continue; // 只有鼠能下水
                out.add(new int[]{nr, nc});
            } else if (colorOf(t) != color && canEat(b, r, c, nr, nc)) {
                out.add(new int[]{nr, nc});
            }
        }
        if (lv == 6 || lv == 7) {
            for (int[] d : DIRS) {
                int nr = r + d[0], nc = c + d[1];
                if (!in(nr, nc) || !isWater(nr, nc)) continue;
                boolean blocked = false;
                while (in(nr, nc) && isWater(nr, nc)) {
                    String t = b[nr][nc];
                    if (t != null && rank(t) == 1) { blocked = true; break; } // 河中有鼠挡路
                    nr += d[0]; nc += d[1];
                }
                if (blocked || !in(nr, nc) || ownDen(nr, nc, color)) continue;
                String t = b[nr][nc];
                if (t == null) out.add(new int[]{nr, nc});
                else if (colorOf(t) != color && canEat(b, r, c, nr, nc)) out.add(new int[]{nr, nc});
            }
        }
        return out;
    }

    private static List<int[]> allMoves(String[][] b, char color) {
        List<int[]> out = new ArrayList<int[]>();
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                String p = b[r][c];
                if (p == null || colorOf(p) != color) continue;
                for (int[] m : movesFrom(b, color, r, c)) out.add(new int[]{r, c, m[0], m[1]});
            }
        }
        return out;
    }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static Map<String, Object> moveMap(int fr, int fc, int tr, int tc, String capture) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("from", new int[]{fr, fc});
        m.put("to", new int[]{tr, tc});
        if (capture != null) m.put("capture", capture);
        return m;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        State s = (State) o;
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        if (s.over) return list;
        for (int[] m : allMoves(s.board, s.turn)) {
            list.add(moveMap(m[0], m[1], m[2], m[3], s.board[m[2]][m[3]]));
        }
        return list;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int[] from = rc(mv.get("from")), to = rc(mv.get("to"));
        if (!in(from[0], from[1]) || !in(to[0], to[1])) throw new GameException("着法无效");
        String piece = s.board[from[0]][from[1]];
        if (piece == null) throw new GameException("这里没有棋子");
        if (colorOf(piece) != s.turn) throw new GameException("还没轮到你");
        boolean ok = false;
        for (int[] m : movesFrom(s.board, s.turn, from[0], from[1])) {
            if (m[0] == to[0] && m[1] == to[1]) { ok = true; break; }
        }
        if (!ok) throw new GameException("这步走不了");
        State n = (State) copyState(s);
        String target = n.board[to[0]][to[1]];
        n.board[from[0]][from[1]] = null;
        n.board[to[0]][to[1]] = piece;
        n.count++;
        n.lfr = from[0]; n.lfc = from[1]; n.ltr = to[0]; n.ltc = to[1];
        n.lpiece = piece; n.lcap = target;
        n.idle = target != null ? 0 : s.idle + 1;
        char opp = other(s.turn);
        if (denOwner(to[0], to[1]) == opp) {
            n.over = true; n.winner = s.turn; n.reason = "进入对方兽穴";
            return n;
        }
        boolean anyPiece = false, anyMove = false;
        for (int r = 0; r < ROWS && !anyMove; r++) {
            for (int c = 0; c < COLS; c++) {
                String p = n.board[r][c];
                if (p == null || colorOf(p) != opp) continue;
                anyPiece = true;
                if (!movesFrom(n.board, opp, r, c).isEmpty()) { anyMove = true; break; }
            }
        }
        if (!anyPiece) { n.over = true; n.winner = s.turn; n.reason = "吃光对方棋子"; }
        else if (!anyMove) { n.over = true; n.winner = s.turn; n.reason = "对方无子可走"; }
        else if (n.idle >= DRAW_IDLE) { n.over = true; n.winner = 0; n.reason = "连续 60 回合无吃子，和棋"; }
        else n.turn = opp;
        return n;
    }

    // ---------- AI ----------
    private static int evaluate(String[][] b, char p) {
        char o = other(p);
        int score = 0;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                String s = b[r][c];
                if (s == null) continue;
                char col = colorOf(s);
                int lv = rank(s);
                int v = VALUES[lv];
                int denR = col == 'r' ? 0 : 8;
                int dist = Math.abs(r - denR) + Math.abs(c - 3);
                int adv = (lv >= 6 ? (14 - dist) * 3 : (14 - dist));
                if (isWater(r, c)) adv -= 8;
                char tp = trapOwner(r, c);
                if (tp != 0 && tp != col) adv -= lv * 4; // 站在对方陷阱里危险
                if (col == p) score += v + adv; else score -= v + adv;
            }
        }
        return score;
    }

    private static class TimeUp extends RuntimeException {}

    private static boolean hasAny(String[][] b, char color) {
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            String s = b[r][c];
            if (s != null && colorOf(s) == color) return true;
        }
        return false;
    }

    private int negamax(String[][] b, char p, int depth, int alpha, int beta, long deadline) {
        char o = other(p);
        List<int[]> moves = allMoves(b, p);
        if (moves.isEmpty()) return -99999 - depth * 100;
        for (int[] m : moves) {
            if (denOwner(m[2], m[3]) == o) return 99999 + depth * 100;
        }
        if (depth <= 0) return evaluate(b, p);
        // 吃子优先：先看被吃子价值
        moves.sort((x, y) -> {
            String cx = b[x[2]][x[3]], cy = b[y[2]][y[3]];
            int vx = cx == null ? 0 : VALUES[rank(cx)];
            int vy = cy == null ? 0 : VALUES[rank(cy)];
            return vy - vx;
        });
        int best = Integer.MIN_VALUE;
        for (int[] m : moves) {
            if (System.currentTimeMillis() > deadline) throw new TimeUp();
            String moved = b[m[0]][m[1]], cap = b[m[2]][m[3]];
            b[m[2]][m[3]] = moved; b[m[0]][m[1]] = null;
            int v;
            if (cap != null && !hasAny(b, o)) v = 99999 + depth * 100;
            else v = -negamax(b, o, depth - 1, -beta, -alpha, deadline);
            b[m[0]][m[1]] = moved; b[m[2]][m[3]] = cap;
            if (v > best) best = v;
            if (best > alpha) alpha = best;
            if (alpha >= beta) break;
        }
        return best;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        char me = color.charAt(0), opp = other(me);
        List<int[]> moves = allMoves(s.board, me);
        if (moves.isEmpty()) return null;
        String[][] b = new String[ROWS][];
        for (int r = 0; r < ROWS; r++) b[r] = s.board[r].clone();
        // 能直接进对方兽穴就走
        for (int[] m : moves) if (denOwner(m[2], m[3]) == opp) return moveMap(m[0], m[1], m[2], m[3], b[m[2]][m[3]]);
        if ("easy".equals(level)) {
            // 简单：偏爱吃子和靠近对方兽穴，前 4 名随机
            List<int[]> sorted = new ArrayList<int[]>(moves);
            sorted.sort((x, y) -> roughScore(b, me, y) - roughScore(b, me, x));
            int[] pick = sorted.get(rnd.nextInt(Math.min(4, sorted.size())));
            return moveMap(pick[0], pick[1], pick[2], pick[3], b[pick[2]][pick[3]]);
        }
        int depth = "hard".equals(level) ? 3 : 2;
        long deadline = System.currentTimeMillis() + ("hard".equals(level) ? 800 : 260);
        int[] best = null;
        int bestV = Integer.MIN_VALUE;
        boolean timeout = false;
        for (int[] m : moves) {
            String moved = b[m[0]][m[1]], cap = b[m[2]][m[3]];
            b[m[2]][m[3]] = moved; b[m[0]][m[1]] = null;
            int v;
            if (cap != null && !hasAny(b, opp)) v = 99999;
            else {
                try { v = -negamax(b, opp, depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, deadline); }
                catch (TimeUp e) { v = Integer.MIN_VALUE; timeout = true; }
            }
            b[m[0]][m[1]] = moved; b[m[2]][m[3]] = cap;
            if (v > bestV) { bestV = v; best = m; }
            if (timeout) break;
        }
        if (best == null) best = moves.get(0);
        return moveMap(best[0], best[1], best[2], best[3], s.board[best[2]][best[3]]);
    }

    /** 简单档的粗略打分：先看吃子价值，再看是否更接近对方兽穴。 */
    private static int roughScore(String[][] b, char me, int[] m) {
        String cap = b[m[2]][m[3]];
        String mv = b[m[0]][m[1]];
        int score = cap == null ? 0 : VALUES[rank(cap)] * 3;
        int denR = me == 'r' ? 0 : 8;
        int before = Math.abs(m[0] - denR) + Math.abs(m[1] - 3);
        int after = Math.abs(m[2] - denR) + Math.abs(m[3] - 3);
        score += (before - after) * (rank(mv) >= 6 ? 8 : 4);
        // 跳过河加分
        if (Math.abs(m[2] - m[0]) > 1 || Math.abs(m[3] - m[1]) > 1) score += 18;
        return score;
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "normal");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        State s = (State) o;
        int[] from = rc(mv.get("from")), to = rc(mv.get("to"));
        if (from[0] < 0 || to[0] < 0) return "";
        String piece = s.board[from[0]][from[1]];
        if (piece == null) return "";
        String cap = s.board[to[0]][to[1]];
        String label = NAMES[rank(piece)] + " " + cell(from[0], from[1]) + "→" + cell(to[0], to[1]);
        if (cap != null) label += " 吃" + NAMES[rank(cap)];
        return label;
    }

    private static String cell(int r, int c) {
        return "" + (char) ('A' + c) + (r + 1);
    }

    @Override public Object forceEnd(Object o, String winner, String reason) {
        State n = (State) copyState(o);
        n.over = true; n.winner = winner == null ? 0 : winner.charAt(0); n.reason = reason;
        return n;
    }

    @Override public String[][] boardGrid(Object o) {
        String[][] b = ((State) o).board;
        String[][] out = new String[b.length][];
        for (int r = 0; r < b.length; r++) out[r] = b[r].clone();
        return out;
    }

    @Override public String stateJson(Object o) {
        State s = (State) o;
        StringBuilder sb = new StringBuilder();
        sb.append("{\"board\":[");
        for (int r = 0; r < ROWS; r++) {
            if (r > 0) sb.append(',');
            sb.append('[');
            for (int c = 0; c < COLS; c++) {
                if (c > 0) sb.append(',');
                if (s.board[r][c] == null) sb.append("null"); else sb.append('"').append(s.board[r][c]).append('"');
            }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"count\":").append(s.count);
        sb.append(",\"lastMove\":");
        if (s.lpiece == null) sb.append("null");
        else {
            sb.append("{\"from\":[").append(s.lfr).append(',').append(s.lfc).append("],\"to\":[")
              .append(s.ltr).append(',').append(s.ltc).append("],\"piece\":\"").append(s.lpiece)
              .append("\",\"captured\":").append(s.lcap == null ? "null" : "\"" + s.lcap + "\"").append('}');
        }
        sb.append(",\"idle\":").append(s.idle);
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
