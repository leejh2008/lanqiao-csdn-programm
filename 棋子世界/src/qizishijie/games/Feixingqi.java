package qizishijie.games;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;

/**
 * 飞行棋（双人简化版）：红（0 号位）与黑（26 号位）各 4 架飞机，红先。
 * 每回合先掷骰子（1-6）：掷出 6 可让一架停机的飞机起飞（放到起点），也可让已在途的飞机前进 6 步；
 * 掷出 6 后走完可再掷一次。飞机沿 52 格环形航线前进，走满 50 格后进入自己的 6 格归航跑道，
 * 再走满 6 格（终点）即完成；超出终点的点数不能走。落在对方飞机所在的航线上可将其击落回机场。
 * 四架飞机全部到达终点者胜；全程超过 400 手判和。
 */
public class Feixingqi extends Game {
    public static final int PLANES = 4, TRACK = 52, MAIN = 50, HOME_END = 56;
    public static final int START_RED = 0, START_BLACK = 26;
    private final Random rnd = new Random();

    public static class State {
        /** pos[0]=红方 4 架、pos[1]=黑方 4 架：-1 停机坪，0..49 主航线（相对自己起点的步数），50..55 归航跑道，56 终点。 */
        public int[][] pos = new int[2][PLANES];
        public char turn = 'r';
        public int dice = 0;
        public int lastColor = 0, lastPiece = -1, lastFrom = -1, lastTo = -1;
        public int lastDice = 0;
        public boolean lastRollOnly = false;
        public int plies = 0;
        public boolean over = false;
        public char winner = 0;
        public String reason = null;

        public State() {
            for (int c = 0; c < 2; c++) for (int i = 0; i < PLANES; i++) pos[c][i] = -1;
        }
    }

    public static int colorIndex(char c) { return c == 'r' ? 0 : 1; }
    public static int startOf(char c) { return c == 'r' ? START_RED : START_BLACK; }
    /** 相对步数 → 52 格环形航线上的绝对格号。 */
    public static int absCell(char color, int rel) { return (startOf(color) + rel) % TRACK; }

    @Override public String id() { return "feixingqi"; }
    @Override public String name() { return "飞行棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() { return new State(); }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int c = 0; c < 2; c++) n.pos[c] = s.pos[c].clone();
        n.turn = s.turn; n.dice = s.dice;
        n.lastColor = s.lastColor; n.lastPiece = s.lastPiece; n.lastFrom = s.lastFrom; n.lastTo = s.lastTo;
        n.lastDice = s.lastDice; n.lastRollOnly = s.lastRollOnly;
        n.plies = s.plies; n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }
    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static boolean canMove(int p, int dice) {
        if (p >= HOME_END) return false;
        if (p < 0) return dice == 6;
        return p + dice <= HOME_END;
    }

    private static boolean anyMove(State s, char color, int dice) {
        int ci = colorIndex(color);
        for (int i = 0; i < PLANES; i++) if (canMove(s.pos[ci][i], dice)) return true;
        return false;
    }

    /** 走一步并处理击落、胜负。返回新状态。 */
    private State movePiece(State s, int piece, boolean applyDice) {
        State n = (State) copyState(s);
        char me = s.turn;
        int ci = colorIndex(me), oi = 1 - ci;
        int d = s.dice;
        int from = s.pos[ci][piece];
        int to = from < 0 ? 0 : from + d;
        n.pos[ci][piece] = to;
        // 落在主航线上：击落同格的对方飞机
        if (to <= 49) {
            int abs = absCell(me, to);
            for (int i = 0; i < PLANES; i++) {
                int op = n.pos[oi][i];
                if (op < 0 || op > 49) continue;
                if (absCell(other(me), op) == abs) n.pos[oi][i] = -1;
            }
        }
        n.lastColor = me; n.lastPiece = piece; n.lastFrom = from; n.lastTo = to; n.lastDice = d;
        n.lastRollOnly = false;
        n.plies++;
        n.dice = 0;
        // 检查是否全部到达终点
        boolean all = true;
        for (int i = 0; i < PLANES; i++) if (n.pos[ci][i] != HOME_END) all = false;
        if (all) {
            n.over = true; n.winner = me; n.reason = "四架飞机全部到达终点";
            return n;
        }
        if (n.plies > 400) {
            n.over = true; n.winner = 0; n.reason = "回合过多，判和";
            return n;
        }
        // 掷出 6 可再掷一次
        n.turn = d == 6 ? me : other(me);
        return n;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        State s = (State) o;
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        if (s.over) return out;
        if (s.dice == 0) {
            out.add(rollMove());
            return out;
        }
        int ci = colorIndex(s.turn);
        for (int i = 0; i < PLANES; i++) if (canMove(s.pos[ci][i], s.dice)) out.add(pieceMove(i));
        return out;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        if (mv != null && mv.containsKey("roll")) {
            if (s.dice != 0) throw new GameException("已经掷过骰子，请选择要移动的飞机");
            int d = 1 + rnd.nextInt(6);
            State n = (State) copyState(s);
            n.dice = d;
            n.lastDice = d; n.lastRollOnly = true; n.lastColor = s.turn;
            n.plies++;
            if (!anyMove(n, s.turn, d)) {
                // 无子可动：换手
                n.dice = 0;
                n.turn = other(s.turn);
            }
            if (n.plies > 400) {
                n.over = true; n.winner = 0; n.reason = "回合过多，判和";
            }
            return n;
        }
        if (s.dice == 0) throw new GameException("请先掷骰子");
        int piece = num(mv, "piece");
        if (piece < 0 || piece >= PLANES) throw new GameException("飞机编号无效");
        int ci = colorIndex(s.turn);
        if (!canMove(s.pos[ci][piece], s.dice)) throw new GameException("这架飞机现在不能移动");
        return movePiece(s, piece, true);
    }

    private static Map<String, Object> rollMove() {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("roll", 1);
        return m;
    }
    private static Map<String, Object> pieceMove(int i) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("piece", i);
        return m;
    }

    // ---------- AI ----------
    private int scoreMove(State s, char me, int piece) {
        int ci = colorIndex(me), oi = 1 - ci;
        int d = s.dice;
        int from = s.pos[ci][piece];
        int to = from < 0 ? 0 : from + d;
        int sc = 0;
        if (to == HOME_END) sc += 1200;
        else if (to >= MAIN) sc += 160 + to;          // 进入归航跑道很安全
        else sc += to * 2;
        if (from < 0) sc += 120;                       // 起飞价值高
        if (to <= 49) {
            int abs = absCell(me, to);
            for (int i = 0; i < PLANES; i++) {
                int op = s.pos[oi][i];
                if (op >= 0 && op <= 49 && absCell(other(me), op) == abs) sc += 450; // 击落
            }
            // 风险评估：对方在后方 1..6 格内
            for (int i = 0; i < PLANES; i++) {
                int op = s.pos[oi][i];
                if (op < 0 || op > 49) continue;
                int oabs = absCell(other(me), op);
                int dist = (abs - oabs + TRACK) % TRACK;
                if (dist >= 1 && dist <= 6) sc -= 45;
            }
        }
        // 站在主航线上的己方飞机被击落风险本来就存在，前进总比停滞好
        return sc;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        char me = color.charAt(0);
        if (s.dice == 0) return rollMove();
        int ci = colorIndex(me);
        List<Integer> cand = new ArrayList<Integer>();
        for (int i = 0; i < PLANES; i++) if (canMove(s.pos[ci][i], s.dice)) cand.add(i);
        if (cand.isEmpty()) return null;
        if ("easy".equals(level) && rnd.nextInt(100) < 60) return pieceMove(cand.get(rnd.nextInt(cand.size())));
        int best = cand.get(0), bestV = Integer.MIN_VALUE;
        for (int i : cand) {
            int v = scoreMove(s, me, i);
            if ("normal".equals(level)) v += rnd.nextInt(8);
            if (v > bestV) { bestV = v; best = i; }
        }
        return pieceMove(best);
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "hard");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        State s = (State) o;
        String who = colorLabel(String.valueOf(s.turn));
        if (mv != null && mv.containsKey("roll")) {
            // 骰子结果记录在本状态里不现实，这里只给动作说明
            return who + "掷骰子";
        }
        int piece = num(mv, "piece");
        if (piece < 0) return "";
        int ci = colorIndex(s.turn);
        int from = s.pos[ci][piece];
        int d = s.dice;
        if (from < 0) return who + " " + (piece + 1) + " 号机 起飞（掷出 " + d + "）";
        int to = from + d;
        String act = to >= HOME_END ? "到达终点" : (to >= MAIN ? "进入归航道" : "前进 " + d + " 格");
        return who + " " + (piece + 1) + " 号机 " + act;
    }

    @Override public Object forceEnd(Object o, String winner, String reason) {
        State n = (State) copyState(o);
        n.over = true; n.winner = winner == null ? 0 : winner.charAt(0); n.reason = reason; n.dice = 0;
        return n;
    }

    @Override public String stateJson(Object o) {
        State s = (State) o;
        StringBuilder sb = new StringBuilder();
        sb.append("{\"pos\":[");
        for (int c = 0; c < 2; c++) {
            if (c > 0) sb.append(',');
            sb.append('[');
            for (int i = 0; i < PLANES; i++) { if (i > 0) sb.append(','); sb.append(s.pos[c][i]); }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"dice\":").append(s.dice);
        sb.append(",\"lastDice\":").append(s.lastDice);
        sb.append(",\"last\":");
        if (s.lastColor == 0) sb.append("null");
        else {
            sb.append("{\"color\":\"").append(s.lastColor).append("\",\"piece\":").append(s.lastPiece)
              .append(",\"from\":").append(s.lastFrom).append(",\"to\":").append(s.lastTo)
              .append(",\"rollOnly\":").append(s.lastRollOnly).append('}');
        }
        sb.append(",\"plies\":").append(s.plies);
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
