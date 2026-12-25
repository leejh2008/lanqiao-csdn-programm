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
 * 国际跳棋 8×8（英式跳棋）：黑先，兵斜前走，吃子必吃、可连跳，到底线升王，王一步走。
 * 棋盘 (r+c)%2==1 的深色格为有效格。
 */
public class Draughts extends Game {
    private static final int N = 8;
    private static final int MATE = 100000;
    private final Random rnd = new Random();

    static class DMove {
        int fr, fc;
        List<int[]> path = new ArrayList<int[]>();   // 依次落点
        List<int[]> caps = new ArrayList<int[]>();   // 被吃子位置
        boolean promoted;
        DMove copy() {
            DMove m = new DMove();
            m.fr = fr; m.fc = fc;
            for (int[] p : path) m.path.add(p.clone());
            for (int[] p : caps) m.caps.add(p.clone());
            m.promoted = promoted;
            return m;
        }
    }

    public static class State {
        public char[][] board = new char[N][N]; // 0 / b B w W
        public char turn = 'b';
        public int idle = 0, count = 0;
        public DMove last = null;
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
        public HashMap<String, Integer> posCounts = new HashMap<String, Integer>();
    }

    @Override public String id() { return "draughts"; }
    @Override public String name() { return "国际跳棋"; }
    @Override public String firstColor() { return "b"; }
    @Override public String secondColor() { return "w"; }

    @Override public Object createState() {
        State s = new State();
        for (int r = 0; r < 3; r++) for (int c = 0; c < N; c++) if ((r + c) % 2 == 1) s.board[r][c] = 'b';
        for (int r = 5; r < 8; r++) for (int c = 0; c < N; c++) if ((r + c) % 2 == 1) s.board[r][c] = 'w';
        s.posCounts.put(posKey(s), 1);
        return s;
    }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < N; r++) n.board[r] = s.board[r].clone();
        n.turn = s.turn; n.idle = s.idle; n.count = s.count; n.last = s.last;
        n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        n.posCounts = new HashMap<String, Integer>(s.posCounts);
        return n;
    }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static boolean in(int r, int c) { return r >= 0 && r < N && c >= 0 && c < N; }
    private static char other(char c) { return c == 'b' ? 'w' : 'b'; }
    private static boolean isColor(char piece, char color) {
        return piece != 0 && Character.toLowerCase(piece) == color;
    }
    private static boolean isKing(char piece) { return piece == 'B' || piece == 'W'; }

    private static String posKey(State s) {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) sb.append(s.board[r][c] == 0 ? '.' : s.board[r][c]);
            sb.append('/');
        }
        return sb.append(s.turn).toString();
    }

    private static void jumpDfs(char[][] b, int r, int c, char piece, char color, boolean king,
                                int startR, int startC, List<int[]> path, List<int[]> caps, List<DMove> out) {
        boolean any = false;
        int[] drs = king ? new int[]{1, -1} : new int[]{color == 'b' ? 1 : -1};
        for (int dr : drs) {
            for (int dc = -1; dc <= 1; dc += 2) {
                int mr = r + dr, mc = c + dc, lr = r + 2 * dr, lc = c + 2 * dc;
                if (!in(lr, lc)) continue;
                char mid = b[mr][mc];
                if (mid == 0 || isColor(mid, color)) continue;
                if (b[lr][lc] != 0) continue;
                any = true;
                b[r][c] = 0; b[mr][mc] = 0; b[lr][lc] = piece;
                path.add(new int[]{lr, lc});
                caps.add(new int[]{mr, mc});
                jumpDfs(b, lr, lc, piece, color, king, startR, startC, path, caps, out);
                path.remove(path.size() - 1);
                caps.remove(caps.size() - 1);
                b[lr][lc] = 0; b[mr][mc] = mid; b[r][c] = piece;
            }
        }
        if (!any && !path.isEmpty()) {
            DMove m = new DMove();
            m.fr = startR; m.fc = startC;
            for (int[] p : path) m.path.add(p.clone());
            for (int[] p : caps) m.caps.add(p.clone());
            out.add(m);
        }
    }

    private static List<DMove> genLegal(char[][] b, char color) {
        List<DMove> jumps = new ArrayList<DMove>();
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                char p = b[r][c];
                if (!isColor(p, color)) continue;
                boolean king = isKing(p);
                List<int[]> path = new ArrayList<int[]>();
                List<int[]> caps = new ArrayList<int[]>();
                jumpDfs(b, r, c, p, color, king, r, c, path, caps, jumps);
            }
        }
        if (!jumps.isEmpty()) return jumps;
        List<DMove> moves = new ArrayList<DMove>();
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                char p = b[r][c];
                if (!isColor(p, color)) continue;
                boolean king = isKing(p);
                int[] drs = king ? new int[]{1, -1} : new int[]{color == 'b' ? 1 : -1};
                for (int dr : drs) {
                    for (int dc = -1; dc <= 1; dc += 2) {
                        int nr = r + dr, nc = c + dc;
                        if (!in(nr, nc) || b[nr][nc] != 0) continue;
                        DMove m = new DMove();
                        m.fr = r; m.fc = c;
                        m.path.add(new int[]{nr, nc});
                        moves.add(m);
                    }
                }
            }
        }
        return moves;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        State s = (State) o;
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        if (s.over) return out;
        for (DMove m : genLegal(s.board, s.turn)) out.add(moveMap(m));
        return out;
    }

    private static Map<String, Object> moveMap(DMove m) {
        Map<String, Object> mv = new LinkedHashMap<String, Object>();
        mv.put("from", new int[]{m.fr, m.fc});
        List<Object> path = new ArrayList<Object>();
        for (int[] p : m.path) path.add(new int[]{p[0], p[1]});
        mv.put("path", path);
        if (m.promoted) mv.put("promoted", Boolean.TRUE);
        return mv;
    }

    private static State execute(State s, DMove m) {
        State n = new State();
        for (int r = 0; r < N; r++) n.board[r] = s.board[r].clone();
        n.turn = other(s.turn); n.idle = s.idle; n.count = s.count + 1;
        n.posCounts = s.posCounts;
        char piece = n.board[m.fr][m.fc];
        n.board[m.fr][m.fc] = 0;
        for (int[] cap : m.caps) n.board[cap[0]][cap[1]] = 0;
        int[] last = m.path.get(m.path.size() - 1);
        char color = piece != 0 ? Character.toLowerCase(piece) : s.turn;
        char placed = piece;
        boolean promoted = false;
        if (!isKing(piece)) {
            int promoRow = color == 'b' ? 7 : 0;
            if (last[0] == promoRow) { placed = color == 'b' ? 'B' : 'W'; promoted = true; }
        }
        n.board[last[0]][last[1]] = placed;
        DMove lm = m.copy();
        lm.promoted = promoted;
        n.last = lm;
        boolean manMoved = piece == 'b' || piece == 'w';
        if (!m.caps.isEmpty() || manMoved || promoted) n.idle = 0; else n.idle = s.idle + 1;
        return n;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int[] from = rc(mv.get("from"));
        List<Object> pathObj = Json.asList(Json.asMap(mv).get("path"));
        List<int[]> path = new ArrayList<int[]>();
        for (Object p : pathObj) path.add(rc(p));
        if (from[0] < 0 || path.isEmpty()) throw new GameException("着法无效");
        DMove found = null;
        for (DMove m : genLegal(s.board, s.turn)) {
            if (m.fr != from[0] || m.fc != from[1] || m.path.size() != path.size()) continue;
            boolean same = true;
            for (int i = 0; i < path.size(); i++) {
                int[] a = m.path.get(i), b = path.get(i);
                if (a[0] != b[0] || a[1] != b[1]) { same = false; break; }
            }
            if (same) { found = m; break; }
        }
        if (found == null) throw new GameException("这一步不符合走子规则");
        State n = execute(s, found);
        // 下一次重复计数要用新状态
        n.posCounts = new HashMap<String, Integer>(s.posCounts);
        char opp = n.turn;
        List<DMove> oppMoves = genLegal(n.board, opp);
        if (oppMoves.isEmpty()) {
            n.over = true; n.winner = s.turn; n.reason = "对方无子可走";
        } else {
            String key = posKey(n);
            int cnt = (n.posCounts.containsKey(key) ? n.posCounts.get(key) : 0) + 1;
            n.posCounts.put(key, cnt);
            if (cnt >= 3) { n.over = true; n.winner = 0; n.reason = "三次重复局面，和棋"; }
            else if (n.idle >= 80) { n.over = true; n.winner = 0; n.reason = "40 回合无吃子，和棋"; }
        }
        return n;
    }

    // ---------- AI ----------
    private static int eval(char[][] b, char aiColor) {
        int score = 0;
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                char p = b[r][c];
                if (p == 0) continue;
                char col = Character.toLowerCase(p);
                int v;
                if (isKing(p)) v = 180;
                else v = 100 + (col == 'b' ? r : (7 - r)) * 5;
                if (c == 0 || c == 7) v += 4;
                score += col == aiColor ? v : -v;
            }
        }
        return score;
    }

    private static int moveOrder(DMove m) {
        return m.caps.size() * 1000 + (m.promoted ? 500 : 0) + m.path.size();
    }

    private static class Ctx { long deadline; int nodes; boolean timeout; }

    private static int search(State s, int depth, int alpha, int beta, char aiColor, Ctx ctx) {
        if ((ctx.nodes++ & 31) == 0 && System.currentTimeMillis() > ctx.deadline) { ctx.timeout = true; return 0; }
        List<DMove> moves = genLegal(s.board, s.turn);
        if (moves.isEmpty()) return s.turn == aiColor ? -(MATE + depth) : (MATE + depth);
        if (depth <= 0) return eval(s.board, aiColor);
        moves.sort((a, b) -> moveOrder(b) - moveOrder(a));
        int best = s.turn == aiColor ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (DMove m : moves) {
            State next = execute(s, m);
            int val = search(next, depth - 1, alpha, beta, aiColor, ctx);
            if (ctx.timeout) return (best == Integer.MIN_VALUE || best == Integer.MAX_VALUE) ? val : best;
            if (s.turn == aiColor) { if (val > best) best = val; if (best > alpha) alpha = best; }
            else { if (val < best) best = val; if (best < beta) beta = best; }
            if (alpha >= beta) break;
        }
        return best;
    }

    private static class RootResult {
        DMove best;
        List<int[]> scored = new ArrayList<int[]>();
        List<DMove> rootMoves = new ArrayList<DMove>();
    }

    private RootResult rootSearch(State s, char color, int maxDepth, long budget) {
        RootResult res = new RootResult();
        List<DMove> moves = genLegal(s.board, color);
        if (moves.isEmpty()) return res;
        moves.sort((a, b) -> moveOrder(b) - moveOrder(a));
        res.rootMoves = moves;
        Ctx ctx = new Ctx();
        ctx.deadline = System.currentTimeMillis() + budget;
        res.best = moves.get(0);
        for (int depth = 1; depth <= maxDepth; depth++) {
            List<int[]> results = new ArrayList<int[]>();
            int bestVal = Integer.MIN_VALUE;
            DMove depthBest = null;
            boolean aborted = false;
            for (int i = 0; i < moves.size(); i++) {
                DMove m = moves.get(i);
                State next = execute(s, m);
                int val = search(next, depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, color, ctx);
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
        if ("normal".equals(level)) { depth = 3; budget = 700; }
        else if ("hard".equals(level)) { depth = 5; budget = 1800; }
        else if ("hint".equals(level)) { depth = 3; budget = 400; }
        RootResult res = rootSearch(s, c, depth, budget);
        if (res.best == null) return null;
        if ("easy".equals(level) && res.scored.size() > 1) {
            List<int[]> sorted = new ArrayList<int[]>(res.scored);
            sorted.sort((a, b) -> b[1] - a[1]);
            int n = Math.min(3, sorted.size());
            return moveMap(res.rootMoves.get(sorted.get(rnd.nextInt(n))[0]));
        }
        return moveMap(res.best);
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "hint");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        int[] from = rc(mv.get("from"));
        List<Object> path = Json.asList(Json.asMap(mv).get("path"));
        if (from[0] < 0 || path.isEmpty()) return "";
        int[] last = rc(path.get(path.size() - 1));
        return "(" + (from[1] + 1) + "," + (from[0] + 1) + ")→(" + (last[1] + 1) + "," + (last[0] + 1) + ")";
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
            for (int c = 0; c < N; c++) {
                if (c > 0) sb.append(',');
                if (s.board[r][c] == 0) sb.append("null"); else sb.append('"').append(s.board[r][c]).append('"');
            }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"idle\":").append(s.idle).append(",\"count\":").append(s.count);
        sb.append(",\"lastMove\":");
        if (s.last == null) sb.append("null");
        else {
            sb.append("{\"from\":[").append(s.last.fr).append(',').append(s.last.fc).append("],\"path\":[");
            for (int i = 0; i < s.last.path.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append('[').append(s.last.path.get(i)[0]).append(',').append(s.last.path.get(i)[1]).append(']');
            }
            sb.append("],\"captures\":[");
            for (int i = 0; i < s.last.caps.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append('[').append(s.last.caps.get(i)[0]).append(',').append(s.last.caps.get(i)[1]).append(']');
            }
            sb.append("],\"promoted\":").append(s.last.promoted).append('}');
        }
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }

    @Override public String[][] boardGrid(Object o) {
        char[][] b = ((State) o).board;
        String[][] out = new String[b.length][b.length];
        for (int r = 0; r < b.length; r++) {
            for (int c = 0; c < b.length; c++) {
                if (b[r][c] != 0) out[r][c] = String.valueOf(b[r][c]);
            }
        }
        return out;
    }
}
