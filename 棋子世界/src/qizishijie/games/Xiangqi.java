package qizishijie.games;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import qizishijie.core.Game;
import qizishijie.core.GameException;
import qizishijie.core.Json;

/** 中国象棋：10×9，红先；含马腿、象眼、炮架、将帅照面、将死、困毙、60 回合与三次重复和棋。 */
public class Xiangqi extends Game {
    public static final int ROWS = 10, COLS = 9;
    private static final int[] VAL = new int[128];
    private static final int MATE = 900000;

    static {
        VAL['K'] = 100000; VAL['R'] = 900; VAL['C'] = 450; VAL['N'] = 400;
        VAL['B'] = 200; VAL['A'] = 200; VAL['P'] = 100;
    }

    private static final String[][] NAMES = {
        {"帅", "仕", "相", "马", "车", "炮", "兵"}, // r 下标按 K A B N R C P
        {"将", "士", "象", "马", "车", "炮", "卒"},
    };
    private static final String ORDER = "KABN RCP".replace(" ", ""); // K A B N R C P
    private static int typeIndex(char t) { return ORDER.indexOf(t); }

    static class XMove {
        int fr, fc, tr, tc;
        String piece, captured;
        XMove(int fr, int fc, int tr, int tc) { this.fr = fr; this.fc = fc; this.tr = tr; this.tc = tc; }
    }

    public static class State {
        String[][] board = new String[ROWS][COLS];
        char turn = 'r';
        char check = 0;
        int noCapture = 0, count = 0;
        XMove last = null;
        boolean over = false;
        char winner = 0;
        String reason = null;
        HashMap<String, Integer> posCounts = new HashMap<String, Integer>();
    }

    @Override public String id() { return "xiangqi"; }
    @Override public String name() { return "中国象棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() {
        State s = new State();
        String[] back = {"R", "N", "B", "A", "K", "A", "B", "N", "R"};
        for (int c = 0; c < COLS; c++) {
            s.board[0][c] = "b" + back[c];
            s.board[9][c] = "r" + back[c];
        }
        s.board[2][1] = "bC"; s.board[2][7] = "bC";
        s.board[7][1] = "rC"; s.board[7][7] = "rC";
        for (int c = 0; c < COLS; c += 2) { s.board[3][c] = "bP"; s.board[6][c] = "rP"; }
        s.posCounts.put(posKey(s), 1);
        return s;
    }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < ROWS; r++) n.board[r] = s.board[r].clone();
        n.turn = s.turn; n.check = s.check; n.noCapture = s.noCapture; n.count = s.count;
        n.last = s.last; n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        n.posCounts = new HashMap<String, Integer>(s.posCounts);
        return n;
    }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static boolean inBoard(int r, int c) { return r >= 0 && r < ROWS && c >= 0 && c < COLS; }
    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }

    private static String posKey(State s) {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) sb.append(s.board[r][c] == null ? ".." : s.board[r][c]);
            sb.append('/');
        }
        return sb.append(s.turn).toString();
    }

    private static List<XMove> genPseudo(String[][] b, char color) {
        List<XMove> moves = new ArrayList<XMove>();
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                String p = b[r][c];
                if (p == null || p.charAt(0) != color) continue;
                char t = p.charAt(1);
                if (t == 'K') {
                    int lo = color == 'r' ? 7 : 0, hi = color == 'r' ? 9 : 2;
                    int[][] st = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                    for (int[] d : st) {
                        int nr = r + d[0], nc = c + d[1];
                        if (nr >= lo && nr <= hi && nc >= 3 && nc <= 5) addMove(b, moves, r, c, nr, nc, color);
                    }
                } else if (t == 'A') {
                    int lo = color == 'r' ? 7 : 0, hi = color == 'r' ? 9 : 2;
                    int[][] st = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
                    for (int[] d : st) {
                        int nr = r + d[0], nc = c + d[1];
                        if (nr >= lo && nr <= hi && nc >= 3 && nc <= 5) addMove(b, moves, r, c, nr, nc, color);
                    }
                } else if (t == 'B') {
                    int[][] st = {{2, 2}, {2, -2}, {-2, 2}, {-2, -2}};
                    for (int[] d : st) {
                        int nr = r + d[0], nc = c + d[1];
                        if (!inBoard(nr, nc)) continue;
                        if (color == 'r' && nr < 5) continue;
                        if (color == 'b' && nr > 4) continue;
                        if (b[r + d[0] / 2][c + d[1] / 2] != null) continue;
                        addMove(b, moves, r, c, nr, nc, color);
                    }
                } else if (t == 'N') {
                    int[][] st = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}};
                    for (int[] d : st) {
                        int nr = r + d[0], nc = c + d[1];
                        if (!inBoard(nr, nc)) continue;
                        int lr = Math.abs(d[0]) == 2 ? r + (d[0] > 0 ? 1 : -1) : r;
                        int lc = Math.abs(d[1]) == 2 ? c + (d[1] > 0 ? 1 : -1) : c;
                        if (b[lr][lc] != null) continue;
                        addMove(b, moves, r, c, nr, nc, color);
                    }
                } else if (t == 'R') {
                    int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                    for (int[] d : dirs) {
                        int nr = r + d[0], nc = c + d[1];
                        while (inBoard(nr, nc)) {
                            String q = b[nr][nc];
                            if (q == null) moves.add(new XMove(r, c, nr, nc));
                            else { if (q.charAt(0) != color) moves.add(new XMove(r, c, nr, nc)); break; }
                            nr += d[0]; nc += d[1];
                        }
                    }
                } else if (t == 'C') {
                    int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                    for (int[] d : dirs) {
                        int nr = r + d[0], nc = c + d[1];
                        boolean screen = false;
                        while (inBoard(nr, nc)) {
                            String q = b[nr][nc];
                            if (!screen) {
                                if (q == null) moves.add(new XMove(r, c, nr, nc));
                                else screen = true;
                            } else if (q != null) {
                                if (q.charAt(0) != color) moves.add(new XMove(r, c, nr, nc));
                                break;
                            }
                            nr += d[0]; nc += d[1];
                        }
                    }
                } else if (t == 'P') {
                    int dr = color == 'r' ? -1 : 1;
                    addMove(b, moves, r, c, r + dr, c, color);
                    boolean crossed = color == 'r' ? r <= 4 : r >= 5;
                    if (crossed) {
                        addMove(b, moves, r, c, r, c - 1, color);
                        addMove(b, moves, r, c, r, c + 1, color);
                    }
                }
            }
        }
        return moves;
    }

    private static void addMove(String[][] b, List<XMove> moves, int fr, int fc, int tr, int tc, char color) {
        if (!inBoard(tr, tc)) return;
        String q = b[tr][tc];
        if (q != null && q.charAt(0) == color) return;
        moves.add(new XMove(fr, fc, tr, tc));
    }

    private static String make(String[][] b, XMove m) {
        String cap = b[m.tr][m.tc];
        b[m.tr][m.tc] = b[m.fr][m.fc];
        b[m.fr][m.fc] = null;
        m.piece = b[m.tr][m.tc];
        m.captured = cap;
        return cap;
    }

    private static void unmake(String[][] b, XMove m, String cap) {
        b[m.fr][m.fc] = b[m.tr][m.tc];
        b[m.tr][m.tc] = cap;
    }

    private static boolean inCheck(String[][] b, char color) {
        int kr = -1, kc = -1;
        for (int r = 0; r < ROWS && kr < 0; r++) {
            for (int c = 0; c < COLS; c++) {
                if ((color + "K").equals(b[r][c])) { kr = r; kc = c; break; }
            }
        }
        if (kr < 0) return true;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) {
            int r = kr + d[0], c = kc + d[1], screen = 0;
            while (inBoard(r, c)) {
                String p = b[r][c];
                if (p != null) {
                    if (screen == 0) {
                        if (p.charAt(0) != color) {
                            if (p.charAt(1) == 'R') return true;
                            if (p.charAt(1) == 'K' && d[1] == 0) return true;
                        }
                        screen = 1;
                    } else {
                        if (p.charAt(0) != color && p.charAt(1) == 'C') return true;
                        break;
                    }
                }
                r += d[0]; c += d[1];
            }
        }
        int[][] nSteps = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}};
        char opp = other(color);
        for (int[] d : nSteps) {
            int nr = kr + d[0], nc = kc + d[1];
            if (!inBoard(nr, nc) || !(opp + "N").equals(b[nr][nc])) continue;
            int lr = Math.abs(d[0]) == 2 ? nr - (d[0] > 0 ? 1 : -1) : nr;
            int lc = Math.abs(d[1]) == 2 ? nc - (d[1] > 0 ? 1 : -1) : nc;
            if (b[lr][lc] == null) return true;
        }
        if (color == 'r') {
            if (inBoard(kr - 1, kc) && "bP".equals(b[kr - 1][kc])) return true;
            for (int dc = -1; dc <= 1; dc += 2) {
                if (inBoard(kr, kc + dc) && "bP".equals(b[kr][kc + dc]) && kr >= 5) return true;
            }
        } else {
            if (inBoard(kr + 1, kc) && "rP".equals(b[kr + 1][kc])) return true;
            for (int dc = -1; dc <= 1; dc += 2) {
                if (inBoard(kr, kc + dc) && "rP".equals(b[kr][kc + dc]) && kr <= 4) return true;
            }
        }
        return false;
    }

    private static List<XMove> genLegal(String[][] b, char color) {
        List<XMove> pseudo = genPseudo(b, color);
        List<XMove> legal = new ArrayList<XMove>();
        for (XMove m : pseudo) {
            String cap = make(b, m);
            if (!inCheck(b, color)) legal.add(m);
            unmake(b, m, cap);
        }
        return legal;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        State s = (State) o;
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        if (s.over) return out;
        for (XMove m : genLegal(s.board, s.turn)) out.add(moveMap(m));
        return out;
    }

    private static Map<String, Object> moveMap(XMove m) {
        Map<String, Object> mv = new LinkedHashMap<String, Object>();
        mv.put("from", new int[]{m.fr, m.fc});
        mv.put("to", new int[]{m.tr, m.tc});
        return mv;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int[] from = rc(mv.get("from")), to = rc(mv.get("to"));
        XMove found = null;
        for (XMove m : genLegal(s.board, s.turn)) {
            if (m.fr == from[0] && m.fc == from[1] && m.tr == to[0] && m.tc == to[1]) { found = m; break; }
        }
        if (found == null) throw new GameException("这一步不符合走子规则");
        State n = (State) copyState(s);
        String cap = make(n.board, found);
        n.last = found;
        n.count++;
        n.noCapture = cap != null ? 0 : n.noCapture + 1;
        n.turn = other(s.turn);
        char opp = n.turn;
        n.check = inCheck(n.board, opp) ? opp : 0;
        List<XMove> oppMoves = genLegal(n.board, opp);
        if (oppMoves.isEmpty()) {
            n.over = true; n.winner = s.turn; n.reason = n.check != 0 ? "将死" : "困毙";
        } else {
            String key = posKey(n);
            int cnt = (n.posCounts.containsKey(key) ? n.posCounts.get(key) : 0) + 1;
            n.posCounts.put(key, cnt);
            if (cnt >= 3) { n.over = true; n.winner = 0; n.reason = "三次重复局面，和棋"; }
            else if (n.noCapture >= 120) { n.over = true; n.winner = 0; n.reason = "60 回合无吃子，和棋"; }
        }
        return n;
    }

    // ---------- AI ----------
    private static int posBonus(String p, int r, int c) {
        char t = p.charAt(1), col = p.charAt(0);
        if (t == 'P') {
            if (col == 'r') return (6 - r) * 12 + (r <= 4 ? 25 : 0);
            return (r - 3) * 12 + (r >= 5 ? 25 : 0);
        }
        if (t == 'N') return (4 - Math.abs(c - 4)) * 3 + (col == 'r' ? Math.max(0, 6 - r) : Math.max(0, r - 3)) * 2;
        if (t == 'R' || t == 'C') return (4 - Math.abs(c - 4)) * 2;
        return 0;
    }

    private static int eval(String[][] b, char aiColor) {
        int score = 0;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                String p = b[r][c];
                if (p == null) continue;
                int v = VAL[p.charAt(1)] + posBonus(p, r, c);
                score += p.charAt(0) == aiColor ? v : -v;
            }
        }
        return score;
    }

    private static int orderScore(String[][] b, XMove m) {
        String target = b[m.tr][m.tc];
        String mover = b[m.fr][m.fc];
        int s = 0;
        if (target != null) s += VAL[target.charAt(1)] * 10 - VAL[mover.charAt(1)];
        return s;
    }

    private static class Ctx {
        long deadline;
        int nodes;
        boolean timeout;
    }

    private static int search(String[][] b, char color, int depth, int alpha, int beta, char aiColor, Ctx ctx) {
        if ((ctx.nodes++ & 63) == 0 && System.currentTimeMillis() > ctx.deadline) { ctx.timeout = true; return 0; }
        List<XMove> moves = genLegal(b, color);
        if (moves.isEmpty()) return color == aiColor ? -(MATE + depth) : (MATE + depth);
        if (depth <= 0) return eval(b, aiColor);
        moves.sort((a, c) -> orderScore(b, c) - orderScore(b, a));
        int best = color == aiColor ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (XMove m : moves) {
            String cap = make(b, m);
            int val = search(b, other(color), depth - 1, alpha, beta, aiColor, ctx);
            unmake(b, m, cap);
            if (ctx.timeout) return (best == Integer.MIN_VALUE || best == Integer.MAX_VALUE) ? val : best;
            if (color == aiColor) {
                if (val > best) best = val;
                if (best > alpha) alpha = best;
            } else {
                if (val < best) best = val;
                if (best < beta) beta = best;
            }
            if (alpha >= beta) break;
        }
        return best;
    }

    private static class RootResult {
        XMove best;
        List<int[]> scored = new ArrayList<int[]>(); // [index, val] 下标指向 rootMoves
        List<XMove> rootMoves = new ArrayList<XMove>();
    }

    private RootResult rootSearch(State s, char color, int maxDepth, long budget) {
        RootResult res = new RootResult();
        String[][] b = new String[ROWS][];
        for (int r = 0; r < ROWS; r++) b[r] = s.board[r].clone();
        List<XMove> moves = genLegal(b, color);
        if (moves.isEmpty()) return res;
        moves.sort((a, c) -> orderScore(b, c) - orderScore(b, a));
        res.rootMoves = moves;
        Ctx ctx = new Ctx();
        ctx.deadline = System.currentTimeMillis() + budget;
        res.best = moves.get(0);
        for (int depth = 1; depth <= maxDepth; depth++) {
            List<int[]> results = new ArrayList<int[]>();
            int bestVal = Integer.MIN_VALUE;
            XMove depthBest = null;
            boolean aborted = false;
            for (int i = 0; i < moves.size(); i++) {
                XMove m = moves.get(i);
                String cap = make(b, m);
                int val = search(b, other(color), depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, color, ctx);
                unmake(b, m, cap);
                if (ctx.timeout) { aborted = true; break; }
                results.add(new int[]{i, val});
                if (val > bestVal) { bestVal = val; depthBest = m; }
            }
            if (aborted) break;
            res.scored = results;
            res.best = depthBest;
            if (Math.abs(bestVal) > MATE) break;
        }
        return res;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        char c = color.charAt(0);
        int depth = 1; long budget = 150;
        if ("normal".equals(level)) { depth = 2; budget = 800; }
        else if ("hard".equals(level)) { depth = 4; budget = 2200; }
        else if ("hint".equals(level)) { depth = 3; budget = 500; }
        RootResult res = rootSearch(s, c, depth, budget);
        if (res.best == null) return null;
        if ("easy".equals(level) && res.scored.size() > 1) {
            List<int[]> sorted = new ArrayList<int[]>(res.scored);
            sorted.sort((a, b) -> b[1] - a[1]);
            int n = Math.min(3, sorted.size());
            int pick = sorted.get(rnd.nextInt(n))[0];
            return moveMap(res.rootMoves.get(pick));
        }
        return moveMap(res.best);
    }

    private final java.util.Random rnd = new java.util.Random();

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "hint");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        State s = (State) o;
        int[] from = rc(mv.get("from")), to = rc(mv.get("to"));
        if (from[0] < 0) return "";
        String p = s.board[from[0]][from[1]];
        String name = "棋子";
        if (p != null) {
            int ci = p.charAt(0) == 'r' ? 0 : 1;
            int ti = typeIndex(p.charAt(1));
            if (ti >= 0) name = NAMES[ci][ti];
        }
        return name + " " + from[1] + "," + from[0] + " → " + to[1] + "," + to[0];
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
            for (int c = 0; c < COLS; c++) {
                if (c > 0) sb.append(',');
                if (s.board[r][c] == null) sb.append("null"); else sb.append('"').append(s.board[r][c]).append('"');
            }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"check\":").append(s.check == 0 ? "null" : "\"" + s.check + "\"");
        sb.append(",\"count\":").append(s.count);
        sb.append(",\"lastMove\":");
        if (s.last == null) sb.append("null");
        else {
            sb.append("{\"from\":[").append(s.last.fr).append(',').append(s.last.fc).append("],\"to\":[")
              .append(s.last.tr).append(',').append(s.last.tc).append("],\"piece\":\"")
              .append(s.last.piece == null ? "" : s.last.piece).append("\",\"captured\":")
              .append(s.last.captured == null ? "null" : "\"" + s.last.captured + "\"").append('}');
        }
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
