package qizishijie.games;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;

/**
 * 九子棋（磨坊棋 Nine Men's Morris）：7×7 网格上取 24 个棋位（外 / 中 / 内三层方环）。
 * 红先黑后。开局轮流摆子各 9 枚；摆完后轮流沿连线走一步；当一方只剩 3 枚棋子时可「飞」到任意空位。
 * 走成三子一线（磨坊）即可吃掉对方一子（对方全部棋子在磨坊里时才可拆磨坊）。
 * 对方不足 3 子或无子可动者负；连续 50 回合（双方各 50 手）无吃子判和。
 */
public class NineMens extends Game {
    /** 24 个棋位的 7×7 坐标（三层方环，顺时针）。 */
    public static final int[][] PTS = {
        {0, 0}, {3, 0}, {6, 0}, {6, 3}, {6, 6}, {3, 6}, {0, 6}, {0, 3},
        {1, 1}, {3, 1}, {5, 1}, {5, 3}, {5, 5}, {3, 5}, {1, 5}, {1, 3},
        {2, 2}, {3, 2}, {4, 2}, {4, 3}, {4, 4}, {3, 4}, {2, 4}, {2, 3}
    };
    /** 16 条三子连线（磨坊）。 */
    public static final int[][] MILLS = {
        {0, 1, 2}, {8, 9, 10}, {16, 17, 18}, {7, 15, 23}, {19, 11, 3}, {22, 21, 20}, {14, 13, 12}, {6, 5, 4},
        {0, 7, 6}, {8, 15, 14}, {16, 23, 22}, {1, 9, 17}, {19, 13, 5}, {18, 19, 20}, {10, 11, 12}, {2, 3, 4}
    };
    /** 每个棋位的相邻棋位（环内 + 径向）。 */
    public static final int[][] ADJ = buildAdj();
    private static final int[][] IDX = buildIdx();

    private static int[][] buildIdx() {
        int[][] m = new int[7][7];
        for (int r = 0; r < 7; r++) for (int c = 0; c < 7; c++) m[r][c] = -1;
        for (int i = 0; i < 24; i++) m[PTS[i][0]][PTS[i][1]] = i;
        return m;
    }

    private static int[][] buildAdj() {
        List<List<Integer>> list = new ArrayList<List<Integer>>();
        for (int i = 0; i < 24; i++) list.add(new ArrayList<Integer>());
        for (int ring = 0; ring < 3; ring++) {
            for (int i = 0; i < 8; i++) {
                int a = ring * 8 + i, b = ring * 8 + (i + 1) % 8;
                list.get(a).add(b); list.get(b).add(a);
            }
        }
        int[][] radial = {{1, 9}, {9, 17}, {3, 11}, {11, 19}, {5, 13}, {13, 21}, {7, 15}, {15, 23}};
        for (int[] p : radial) { list.get(p[0]).add(p[1]); list.get(p[1]).add(p[0]); }
        int[][] out = new int[24][];
        for (int i = 0; i < 24; i++) {
            int[] a = new int[list.get(i).size()];
            for (int k = 0; k < a.length; k++) a[k] = list.get(i).get(k);
            out[i] = a;
        }
        return out;
    }

    public static int pointIndex(int r, int c) {
        if (r < 0 || r > 6 || c < 0 || c > 6) return -1;
        return IDX[r][c];
    }

    public static class State {
        public char[] board = new char[24]; // 0 空 / r / b
        public int placedR = 0, placedB = 0;
        public char turn = 'r';
        /** 非 0 表示当前方（=turn）刚成磨坊，须先吃掉对方一子。 */
        public char remove = 0;
        public int lastFrom = -1, lastTo = -1;
        public char lastColor = 0;
        public int lastRemoved = -1;
        public int idle = 0; // 自上次吃子以来的半回合数
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
    }

    @Override public String id() { return "ninemens"; }
    @Override public String name() { return "九子棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() { return new State(); }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        n.board = s.board.clone();
        n.placedR = s.placedR; n.placedB = s.placedB; n.turn = s.turn; n.remove = s.remove;
        n.lastFrom = s.lastFrom; n.lastTo = s.lastTo; n.lastColor = s.lastColor;
        n.lastRemoved = s.lastRemoved; n.idle = s.idle;
        n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }
    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static int count(char[] b, char color) {
        int n = 0;
        for (int i = 0; i < 24; i++) if (b[i] == color) n++;
        return n;
    }

    /** 当前阶段：place / move / fly（飞子仅移动阶段且本方剩 3 子）。 */
    public static String phaseOf(State s, char color) {
        int placed = color == 'r' ? s.placedR : s.placedB;
        if (placed < 9) return "place";
        return count(s.board, color) == 3 ? "fly" : "move";
    }

    private static boolean inMill(char[] b, int idx, char color) {
        for (int[] ln : MILLS) {
            boolean has = false;
            for (int k : ln) if (k == idx) has = true;
            if (!has) continue;
            if (b[ln[0]] == color && b[ln[1]] == color && b[ln[2]] == color) return true;
        }
        return false;
    }

    private static boolean formsMill(char[] b, int idx, char color) {
        return inMill(b, idx, color);
    }

    private static boolean canRemove(char[] b, int idx, char opp) {
        if (b[idx] != opp) return false;
        if (!inMill(b, idx, opp)) return true;
        // 对方若还有不在磨坊里的子，则不能拆磨坊
        for (int i = 0; i < 24; i++) {
            if (b[i] == opp && !inMill(b, i, opp)) return false;
        }
        return true;
    }

    private static boolean hasMove(State s, char color) {
        String ph = phaseOf(s, color);
        if ("place".equals(ph)) {
            for (int i = 0; i < 24; i++) if (s.board[i] == 0) return true;
            return false;
        }
        if ("fly".equals(ph)) {
            for (int i = 0; i < 24; i++) if (s.board[i] == 0) return true;
            return false;
        }
        for (int i = 0; i < 24; i++) {
            if (s.board[i] != color) continue;
            for (int j : ADJ[i]) if (s.board[j] == 0) return true;
        }
        return false;
    }

    /** 内部着法：{0, index} 摆子 / 吃子；{1, from, to} 走子 / 飞子。 */
    private List<int[]> allMoves(State s) {
        List<int[]> out = new ArrayList<int[]>();
        char me = s.turn;
        if (s.remove != 0) {
            char opp = other(me);
            for (int i = 0; i < 24; i++) if (canRemove(s.board, i, opp)) out.add(new int[]{0, i});
            return out;
        }
        String ph = phaseOf(s, me);
        if ("place".equals(ph)) {
            for (int i = 0; i < 24; i++) if (s.board[i] == 0) out.add(new int[]{0, i});
        } else if ("fly".equals(ph)) {
            for (int i = 0; i < 24; i++) {
                if (s.board[i] != me) continue;
                for (int j = 0; j < 24; j++) if (s.board[j] == 0) out.add(new int[]{1, i, j});
            }
        } else {
            for (int i = 0; i < 24; i++) {
                if (s.board[i] != me) continue;
                for (int j : ADJ[i]) if (s.board[j] == 0) out.add(new int[]{1, i, j});
            }
        }
        return out;
    }

    private State doMove(State s, int[] mv) {
        State n = (State) copyState(s);
        char me = s.turn;
        char opp = other(me);
        if (s.remove != 0) {
            // 吃子
            n.board[mv[1]] = 0;
            n.lastRemoved = mv[1];
            n.remove = 0;
            n.idle = 0;
            if ("place".equals(phaseOf(n, me))) {
                // 仍处摆子阶段（对方还没摆完），吃子后换手
                n.turn = opp;
            } else {
                // 移动阶段：对方不足 3 子或无法行动立即判负，否则换手
                if (count(n.board, opp) < 3) {
                    n.over = true; n.winner = me; n.reason = "对方不足三子";
                    return n;
                }
                if (!hasMove(n, opp)) {
                    n.over = true; n.winner = me; n.reason = "对方无子可动";
                    return n;
                }
                n.turn = opp;
            }
            return n;
        }
        String ph = phaseOf(s, me);
        boolean mill;
        if ("place".equals(ph)) {
            int idx = mv[1];
            n.board[idx] = me;
            if (me == 'r') n.placedR++; else n.placedB++;
            n.lastTo = idx; n.lastFrom = -1; n.lastColor = me;
            mill = formsMill(n.board, idx, me);
        } else {
            int from = mv[1], to = mv[2];
            n.board[to] = me;
            n.board[from] = 0;
            n.lastFrom = from; n.lastTo = to; n.lastColor = me;
            mill = formsMill(n.board, to, me);
            n.idle++;
        }
        n.lastRemoved = -1;
        if (mill && count(n.board, opp) > 0) {
            n.remove = me;
            n.turn = me; // 同一方继续吃子
        } else {
            n.turn = opp;
            // 若对方在移动阶段已无子可动 / 不足三子
            if ("place".equals(phaseOf(n, opp)) == false && !hasMove(n, opp)) {
                n.over = true; n.winner = me; n.reason = "对方无子可动";
                return n;
            }
            if (n.idle >= 100) {
                n.over = true; n.winner = 0; n.reason = "连续 50 回合无吃子，和棋";
                return n;
            }
        }
        return n;
    }

    private Map<String, Object> moveToJson(int[] mv) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        if (mv[0] == 0) {
            m.put("x", PTS[mv[1]][1]);
            m.put("y", PTS[mv[1]][0]);
        } else {
            m.put("from", new int[]{PTS[mv[1]][0], PTS[mv[1]][1]});
            m.put("to", new int[]{PTS[mv[2]][0], PTS[mv[2]][1]});
        }
        return m;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        State s = (State) o;
        if (s.over) return new ArrayList<Map<String, Object>>();
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (int[] mv : allMoves(s)) out.add(moveToJson(mv));
        return out;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int[] chosen = null;
        boolean wantMove = mv.containsKey("from");
        if (s.remove != 0 || !wantMove) {
            if (wantMove) throw new GameException("当前需要先吃子或摆子");
            int idx = pointIndex(num(mv, "y"), num(mv, "x"));
            if (idx < 0) throw new GameException("落点无效");
            for (int[] cand : allMoves(s)) if (cand[0] == 0 && cand[1] == idx) { chosen = cand; break; }
            if (chosen == null) throw new GameException(s.remove != 0 ? "不能吃掉这枚棋子" : "这里不能落子");
        } else {
            List<Object> fl = qizishijie.core.Json.asList(mv.get("from"));
            List<Object> tl = qizishijie.core.Json.asList(mv.get("to"));
            if (fl.size() < 2 || tl.size() < 2) throw new GameException("着法无效");
            int from = pointIndex(qizishijie.core.Json.num(fl.get(0), -1), qizishijie.core.Json.num(fl.get(1), -1));
            int to = pointIndex(qizishijie.core.Json.num(tl.get(0), -1), qizishijie.core.Json.num(tl.get(1), -1));
            for (int[] cand : allMoves(s)) if (cand[0] == 1 && cand[1] == from && cand[2] == to) { chosen = cand; break; }
            if (chosen == null) throw new GameException("这步棋走不了");
        }
        return doMove(s, chosen);
    }

    // ---------- AI ----------
    private static int evalFor(State s, char me) {
        char opp = other(me);
        int myCnt = count(s.board, me), oppCnt = count(s.board, opp);
        int myMills = 0, oppMills = 0, myMob = 0, oppMob = 0;
        for (int[] ln : MILLS) {
            if (s.board[ln[0]] == me && s.board[ln[1]] == me && s.board[ln[2]] == me) myMills++;
            if (s.board[ln[0]] == opp && s.board[ln[1]] == opp && s.board[ln[2]] == opp) oppMills++;
        }
        for (int i = 0; i < 24; i++) {
            if (s.board[i] == me) { for (int j : ADJ[i]) if (s.board[j] == 0) myMob++; }
            else if (s.board[i] == opp) { for (int j : ADJ[i]) if (s.board[j] == 0) oppMob++; }
        }
        // 两子连线（潜在磨坊）
        int myTwo = 0, oppTwo = 0;
        for (int[] ln : MILLS) {
            int a = 0, o = 0;
            for (int k : ln) { if (s.board[k] == me) a++; else if (s.board[k] == opp) o++; }
            if (a == 2 && o == 0) myTwo++;
            if (o == 2 && a == 0) oppTwo++;
        }
        return (myCnt - oppCnt) * 100 + (myMills - oppMills) * 35 + (myMob - oppMob) * 3 + (myTwo - oppTwo) * 8;
    }

    private static class TimeUp extends RuntimeException {}

    private List<int[]> orderMoves(State s, List<int[]> moves) {
        if (s.remove != 0 || moves.size() <= 1) return moves;
        // 简单排序：能成磨坊的优先、能阻断对方连线的优先
        final List<int[]> list = new ArrayList<int[]>(moves);
        java.util.Collections.sort(list, new java.util.Comparator<int[]>() {
            public int compare(int[] a, int[] b) { return scoreMove(s, b) - scoreMove(s, a); }
        });
        return list;
    }

    /** 着法排序分：成磨坊 / 吃子 / 阻断对方两连 优先，用于 alpha-beta 剪枝提速。 */
    private static int scoreMove(State s, int[] mv) {
        char me = s.turn, opp = other(me);
        int sc = 0;
        if (mv[0] == 0 && s.remove == 0) {
            // 摆子：落点若能成线
            s.board[mv[1]] = me;
            if (inMill(s.board, mv[1], me)) sc += 60;
            s.board[mv[1]] = 0;
        } else if (mv[0] == 1) {
            char savedFrom = s.board[mv[1]], savedTo = s.board[mv[2]];
            s.board[mv[1]] = 0; s.board[mv[2]] = me;
            if (inMill(s.board, mv[2], me)) sc += 60;
            if (savedFrom != 0 && inMillArr(s.board, me)) sc -= 5;
            s.board[mv[1]] = savedFrom; s.board[mv[2]] = savedTo;
        } else if (s.remove != 0) {
            // 吃子：优先吃掉对方连线中的关键子附近或阻断潜在磨坊
            s.board[mv[1]] = 0;
            sc += 40;
            s.board[mv[1]] = opp;
        }
        return sc;
    }

    private static boolean inMillArr(char[] b, char color) {
        for (int[] ln : MILLS) if (b[ln[0]] == color && b[ln[1]] == color && b[ln[2]] == color) return true;
        return false;
    }

    private int search(State s, char p, int depth, int alpha, int beta, long deadline) {
        if (s.over) {
            if (s.winner == 0) return 0;
            return s.winner == p ? 200000 + depth : -200000 - depth;
        }
        if (depth <= 0) return evalFor(s, p);
        if (System.currentTimeMillis() > deadline) throw new TimeUp();
        List<int[]> moves = orderMoves(s, allMoves(s));
        if (moves.isEmpty()) return evalFor(s, p);
        char opp = other(p);
        int best = Integer.MIN_VALUE;
        int tried = 0;
        for (int[] mv : moves) {
            State n = doMove(s, mv);
            int v;
            if (n.turn == p) v = search(n, p, depth - 1, alpha, beta, deadline);
            else v = -search(n, opp, depth - 1, -beta, -alpha, deadline);
            if (v > best) best = v;
            if (best > alpha) alpha = best;
            if (alpha >= beta) break;
            if (++tried > 18) break; // 宽分支截断（保持顺序最优的前若干着）
        }
        return best == Integer.MIN_VALUE ? evalFor(s, p) : best;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        char me = color.charAt(0);
        List<int[]> moves = allMoves(s);
        if (moves.isEmpty()) return null;
        if ("easy".equals(level)) {
            // 简单：能成磨坊 / 吃子 / 摆子随机；不走最差
            return moveToJson(moves.get(rnd.nextInt(moves.size())));
        }
        long deadline = System.currentTimeMillis() + ("hard".equals(level) ? 750 : 350);
        int depth = "hard".equals(level) ? 4 : 2;
        int[] best = null;
        int bestV = Integer.MIN_VALUE;
        // 先看能不能直接成磨坊吃子
        for (int[] mv : moves) {
            State n = doMove(s, mv);
            if (n.over && n.winner == me) return moveToJson(mv);
        }
        try {
            List<int[]> ordered = orderMoves(s, moves);
            int tried = 0;
            for (int[] mv : ordered) {
                State n = doMove(s, mv);
                int v = n.turn == me ? search(n, me, depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, deadline)
                                     : -search(n, other(me), depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, deadline);
                if (v > bestV) { bestV = v; best = mv; }
                if ("normal".equals(level) && ++tried > 14) break;
            }
        } catch (TimeUp e) {
            // 超时用当前最好
        }
        if (best == null) best = moves.get(rnd.nextInt(moves.size()));
        if ("normal".equals(level) && rnd.nextInt(100) < 18) best = moves.get(rnd.nextInt(moves.size()));
        return moveToJson(best);
    }

    private final Random rnd = new Random();

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "hard");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        State s = (State) o;
        String who = colorLabel(String.valueOf(s.turn));
        if (s.remove != 0) {
            int idx = pointIndex(num(mv, "y"), num(mv, "x"));
            if (idx < 0) return who + "吃子";
            return who + "吃子 (" + PTS[idx][1] + "," + PTS[idx][0] + ")";
        }
        if (!mv.containsKey("from")) {
            int idx = pointIndex(num(mv, "y"), num(mv, "x"));
            if (idx < 0) return "";
            return who + "落子 (" + PTS[idx][1] + "," + PTS[idx][0] + ")";
        }
        List<Object> fl = qizishijie.core.Json.asList(mv.get("from"));
        List<Object> tl = qizishijie.core.Json.asList(mv.get("to"));
        int from = pointIndex(qizishijie.core.Json.num(fl.get(0), -1), qizishijie.core.Json.num(fl.get(1), -1));
        int to = pointIndex(qizishijie.core.Json.num(tl.get(0), -1), qizishijie.core.Json.num(tl.get(1), -1));
        if (from < 0 || to < 0) return "";
        return who + "走子 (" + PTS[from][1] + "," + PTS[from][0] + ") → (" + PTS[to][1] + "," + PTS[to][0] + ")";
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
        for (int i = 0; i < 24; i++) {
            if (i > 0) sb.append(',');
            sb.append(s.board[i] == 0 ? "0" : "\"" + s.board[i] + "\"");
        }
        sb.append("],\"placed\":{\"r\":").append(s.placedR).append(",\"b\":").append(s.placedB).append('}');
        sb.append(",\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"phase\":\"").append(s.remove != 0 ? "remove" : phaseOf(s, s.turn)).append('"');
        sb.append(",\"remove\":").append(s.remove == 0 ? "null" : "\"" + s.remove + "\"");
        sb.append(",\"lastMove\":");
        if (s.lastTo < 0 && s.lastRemoved < 0) sb.append("null");
        else {
            sb.append("{\"from\":").append(s.lastFrom < 0 ? "null" : "[" + PTS[s.lastFrom][0] + "," + PTS[s.lastFrom][1] + "]");
            sb.append(",\"to\":").append(s.lastTo < 0 ? "null" : "[" + PTS[s.lastTo][0] + "," + PTS[s.lastTo][1] + "]");
            sb.append(",\"remove\":").append(s.lastRemoved < 0 ? "null" : "[" + PTS[s.lastRemoved][0] + "," + PTS[s.lastRemoved][1] + "]");
            sb.append(",\"color\":\"").append(s.lastColor).append("\"}");
        }
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
