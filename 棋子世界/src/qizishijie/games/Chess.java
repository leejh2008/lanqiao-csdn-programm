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

/** 国际象棋：完整走法（王车易位、吃过路兵、升变）、将军、将死、逼和、三次重复、50 回合、子力不足和棋。 */
public class Chess extends Game {
    private static final int MATE = 900000;
    private static final int[] VAL = new int[128];
    static {
        VAL['P'] = 100; VAL['N'] = 320; VAL['B'] = 330; VAL['R'] = 500; VAL['Q'] = 900; VAL['K'] = 0;
    }
    private static final String[] CN = {"", "", "", "", "", "", "", ""};
    private final Random rnd = new Random();

    static class CMove {
        int fr, fc, tr, tc;
        char promotion;   // 0 或 Q/R/B/N
        char castle;      // 0 / 'K' / 'Q'
        boolean enPassant;
        CMove(int fr, int fc, int tr, int tc) { this.fr = fr; this.fc = fc; this.tr = tr; this.tc = tc; }
    }

    public static class State {
        String[][] board = new String[8][8];
        char turn = 'w';
        char check = 0;
        boolean cwK = true, cwQ = true, cbK = true, cbQ = true;
        int epR = -1, epC = -1;
        int halfmove = 0, fullmove = 1, count = 0;
        CMove last = null;
        boolean over = false;
        char winner = 0;
        String reason = null;
        HashMap<String, Integer> posCounts = new HashMap<String, Integer>();
    }

    @Override public String id() { return "chess"; }
    @Override public String name() { return "国际象棋"; }
    @Override public String firstColor() { return "w"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() {
        State s = new State();
        String[] back = {"R", "N", "B", "Q", "K", "B", "N", "R"};
        for (int c = 0; c < 8; c++) {
            s.board[0][c] = "b" + back[c];
            s.board[7][c] = "w" + back[c];
            s.board[1][c] = "bP";
            s.board[6][c] = "wP";
        }
        s.posCounts.put(posKey(s), 1);
        return s;
    }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < 8; r++) n.board[r] = s.board[r].clone();
        n.turn = s.turn; n.check = s.check; n.cwK = s.cwK; n.cwQ = s.cwQ; n.cbK = s.cbK; n.cbQ = s.cbQ;
        n.epR = s.epR; n.epC = s.epC; n.halfmove = s.halfmove; n.fullmove = s.fullmove; n.count = s.count;
        n.last = s.last; n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        n.posCounts = new HashMap<String, Integer>(s.posCounts);
        return n;
    }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static boolean in(int r, int c) { return r >= 0 && r < 8 && c >= 0 && c < 8; }
    private static char other(char c) { return c == 'w' ? 'b' : 'w'; }

    private static String posKey(State s) {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) sb.append(s.board[r][c] == null ? ".." : s.board[r][c]);
            sb.append('/');
        }
        sb.append(s.turn).append(s.cwK ? 'K' : '-').append(s.cwQ ? 'Q' : '-').append(s.cbK ? 'k' : '-').append(s.cbQ ? 'q' : '-');
        sb.append(s.epR).append(',').append(s.epC);
        return sb.toString();
    }

    private static int[] findKing(String[][] b, char color) {
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) if ((color + "K").equals(b[r][c])) return new int[]{r, c};
        return null;
    }

    private static boolean isAttacked(String[][] b, int r, int c, char by) {
        // 兵
        int pr = by == 'w' ? r + 1 : r - 1;
        for (int dc = -1; dc <= 1; dc += 2) {
            if (in(pr, c + dc) && (by + "P").equals(b[pr][c + dc])) return true;
        }
        // 马
        int[][] ns = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}};
        for (int[] d : ns) {
            int nr = r + d[0], nc = c + d[1];
            if (in(nr, nc) && (by + "N").equals(b[nr][nc])) return true;
        }
        // 王
        for (int dr = -1; dr <= 1; dr++) for (int dc = -1; dc <= 1; dc++) {
            if (dr == 0 && dc == 0) continue;
            int nr = r + dr, nc = c + dc;
            if (in(nr, nc) && (by + "K").equals(b[nr][nc])) return true;
        }
        // 直线：车/后
        int[][] orth = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : orth) {
            int nr = r + d[0], nc = c + d[1];
            while (in(nr, nc)) {
                String p = b[nr][nc];
                if (p != null) {
                    if (p.charAt(0) == by && (p.charAt(1) == 'R' || p.charAt(1) == 'Q')) return true;
                    break;
                }
                nr += d[0]; nc += d[1];
            }
        }
        // 斜线：象/后
        int[][] diag = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] d : diag) {
            int nr = r + d[0], nc = c + d[1];
            while (in(nr, nc)) {
                String p = b[nr][nc];
                if (p != null) {
                    if (p.charAt(0) == by && (p.charAt(1) == 'B' || p.charAt(1) == 'Q')) return true;
                    break;
                }
                nr += d[0]; nc += d[1];
            }
        }
        return false;
    }

    private static boolean inCheckBoard(String[][] b, char color) {
        int[] k = findKing(b, color);
        if (k == null) return true;
        return isAttacked(b, k[0], k[1], other(color));
    }

    private static void addPromos(List<CMove> moves, int fr, int fc, int tr, int tc) {
        String ps = "QRBN";
        for (int i = 0; i < 4; i++) {
            CMove m = new CMove(fr, fc, tr, tc);
            m.promotion = ps.charAt(i);
            moves.add(m);
        }
    }

    private static List<CMove> genPseudo(State s) {
        List<CMove> moves = new ArrayList<CMove>();
        char color = s.turn;
        char opp = other(color);
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                String p = s.board[r][c];
                if (p == null || p.charAt(0) != color) continue;
                char t = p.charAt(1);
                if (t == 'P') {
                    int dir = color == 'w' ? -1 : 1;
                    int startRow = color == 'w' ? 6 : 1;
                    int promoRow = color == 'w' ? 0 : 7;
                    int nr = r + dir;
                    if (in(nr, c) && s.board[nr][c] == null) {
                        if (nr == promoRow) addPromos(moves, r, c, nr, c);
                        else moves.add(new CMove(r, c, nr, c));
                        if (r == startRow && s.board[r + 2 * dir][c] == null) moves.add(new CMove(r, c, r + 2 * dir, c));
                    }
                    for (int dc = -1; dc <= 1; dc += 2) {
                        int nc = c + dc;
                        if (!in(nr, nc)) continue;
                        String target = s.board[nr][nc];
                        if (target != null && target.charAt(0) == opp) {
                            if (nr == promoRow) addPromos(moves, r, c, nr, nc);
                            else moves.add(new CMove(r, c, nr, nc));
                        } else if (target == null && nr == s.epR && nc == s.epC) {
                            CMove m = new CMove(r, c, nr, nc);
                            m.enPassant = true;
                            moves.add(m);
                        }
                    }
                } else if (t == 'N') {
                    int[][] ns = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2}, {1, -2}, {1, 2}, {2, -1}, {2, 1}};
                    for (int[] d : ns) {
                        int nr = r + d[0], nc = c + d[1];
                        if (!in(nr, nc)) continue;
                        String q = s.board[nr][nc];
                        if (q == null || q.charAt(0) == opp) moves.add(new CMove(r, c, nr, nc));
                    }
                } else if (t == 'B' || t == 'R' || t == 'Q') {
                    int[][] dirs;
                    if (t == 'B') dirs = new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
                    else if (t == 'R') dirs = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                    else dirs = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
                    for (int[] d : dirs) {
                        int nr = r + d[0], nc = c + d[1];
                        while (in(nr, nc)) {
                            String q = s.board[nr][nc];
                            if (q == null) moves.add(new CMove(r, c, nr, nc));
                            else { if (q.charAt(0) == opp) moves.add(new CMove(r, c, nr, nc)); break; }
                            nr += d[0]; nc += d[1];
                        }
                    }
                } else if (t == 'K') {
                    for (int dr = -1; dr <= 1; dr++) for (int dc = -1; dc <= 1; dc++) {
                        if (dr == 0 && dc == 0) continue;
                        int nr = r + dr, nc = c + dc;
                        if (!in(nr, nc)) continue;
                        String q = s.board[nr][nc];
                        if (q == null || q.charAt(0) == opp) moves.add(new CMove(r, c, nr, nc));
                    }
                    // 王车易位
                    int home = color == 'w' ? 7 : 0;
                    char rook = color == 'w' ? 'w' : 'b';
                    if (r == home && c == 4 && !isAttacked(s.board, home, 4, opp)) {
                        boolean kRight = color == 'w' ? s.cwK : s.cbK;
                        boolean qRight = color == 'w' ? s.cwQ : s.cbQ;
                        if (kRight && (rook + "R").equals(s.board[home][7]) && s.board[home][5] == null && s.board[home][6] == null
                                && !isAttacked(s.board, home, 5, opp) && !isAttacked(s.board, home, 6, opp)) {
                            CMove m = new CMove(home, 4, home, 6); m.castle = 'K'; moves.add(m);
                        }
                        if (qRight && (rook + "R").equals(s.board[home][0]) && s.board[home][1] == null && s.board[home][2] == null
                                && s.board[home][3] == null && !isAttacked(s.board, home, 3, opp) && !isAttacked(s.board, home, 2, opp)) {
                            CMove m = new CMove(home, 4, home, 2); m.castle = 'Q'; moves.add(m);
                        }
                    }
                }
            }
        }
        return moves;
    }

    static class Undo {
        String captured, moved;
        int capR, capC;
        boolean ep;
    }

    private static Undo make(String[][] b, CMove m) {
        Undo u = new Undo();
        u.moved = b[m.fr][m.fc];
        if (m.enPassant) { u.capR = m.fr; u.capC = m.tc; } else { u.capR = m.tr; u.capC = m.tc; }
        u.captured = b[u.capR][u.capC];
        b[u.capR][u.capC] = null;
        b[m.fr][m.fc] = null;
        String placed = u.moved;
        if (m.promotion != 0) placed = placed.charAt(0) + "" + m.promotion;
        b[m.tr][m.tc] = placed;
        if (m.castle != 0) {
            int row = m.fr;
            if (m.castle == 'K') { b[row][5] = b[row][7]; b[row][7] = null; }
            else { b[row][3] = b[row][0]; b[row][0] = null; }
        }
        return u;
    }

    private static void unmake(String[][] b, CMove m, Undo u) {
        if (m.castle != 0) {
            int row = m.fr;
            if (m.castle == 'K') { b[row][7] = b[row][5]; b[row][5] = null; }
            else { b[row][0] = b[row][3]; b[row][3] = null; }
        }
        b[m.tr][m.tc] = null;
        if (u.ep) b[m.fr][m.tc] = u.captured;
        else b[m.tr][m.tc] = u.captured;
        b[m.fr][m.fc] = u.moved;
    }

    private static List<CMove> genLegal(State s) {
        List<CMove> pseudo = genPseudo(s);
        List<CMove> legal = new ArrayList<CMove>();
        char color = s.turn;
        for (CMove m : pseudo) {
            Undo u = make(s.board, m);
            int[] k = findKing(s.board, color);
            boolean ok = k != null && !isAttacked(s.board, k[0], k[1], other(color));
            unmake(s.board, m, u);
            if (ok) legal.add(m);
        }
        return legal;
    }

    private static State applyRaw(State s, CMove m) {
        State n = new State(); // 手工拷贝（比 copyState 轻）
        for (int r = 0; r < 8; r++) n.board[r] = s.board[r].clone();
        n.turn = other(s.turn); n.cwK = s.cwK; n.cwQ = s.cwQ; n.cbK = s.cbK; n.cbQ = s.cbQ;
        n.epR = -1; n.epC = -1; n.halfmove = s.halfmove; n.fullmove = s.fullmove; n.count = s.count + 1;
        Undo u = make(n.board, m);
        n.last = m;
        String moved = u.moved;
        char color = moved.charAt(0);
        char type = moved.charAt(1);
        if (type == 'K') {
            if (color == 'w') { n.cwK = false; n.cwQ = false; } else { n.cbK = false; n.cbQ = false; }
        }
        if (!"wR".equals(n.board[7][7])) n.cwK = false;
        if (!"wR".equals(n.board[7][0])) n.cwQ = false;
        if (!"bR".equals(n.board[0][7])) n.cbK = false;
        if (!"bR".equals(n.board[0][0])) n.cbQ = false;
        if (type == 'P' && Math.abs(m.tr - m.fr) == 2) { n.epR = (m.fr + m.tr) / 2; n.epC = m.fc; }
        if (type == 'P' || u.captured != null) n.halfmove = 0; else n.halfmove = s.halfmove + 1;
        if (s.turn == 'b') n.fullmove = s.fullmove + 1;
        n.turn = other(s.turn);
        return n;
    }

    private static boolean insufficient(String[][] b) {
        int minors = 0;
        int bishopSquareColor = -1;
        boolean onlyBishops = true;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                String p = b[r][c];
                if (p == null || p.charAt(1) == 'K') continue;
                char t = p.charAt(1);
                if (t == 'P' || t == 'R' || t == 'Q') return false;
                minors++;
                if (t == 'N') onlyBishops = false;
                if (t == 'B') {
                    int col = (r + c) % 2;
                    if (bishopSquareColor == -1) bishopSquareColor = col;
                    else if (bishopSquareColor != col) return false;
                }
            }
        }
        if (minors <= 1) return true;
        return onlyBishops;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        State s = (State) o;
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        if (s.over) return out;
        for (CMove m : genLegal(s)) out.add(moveMap(m));
        return out;
    }

    private static Map<String, Object> moveMap(CMove m) {
        Map<String, Object> mv = new LinkedHashMap<String, Object>();
        mv.put("from", new int[]{m.fr, m.fc});
        mv.put("to", new int[]{m.tr, m.tc});
        if (m.promotion != 0) mv.put("promotion", String.valueOf(m.promotion));
        if (m.castle != 0) mv.put("castle", String.valueOf(m.castle));
        if (m.enPassant) mv.put("enPassant", Boolean.TRUE);
        return mv;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int[] from = rc(mv.get("from")), to = rc(mv.get("to"));
        String promo = Json.str(Json.asMap(mv).get("promotion"), "");
        if (!promo.isEmpty()) promo = promo.toUpperCase();
        CMove found = null;
        for (CMove m : genLegal(s)) {
            if (m.fr != from[0] || m.fc != from[1] || m.tr != to[0] || m.tc != to[1]) continue;
            if (m.promotion != 0) {
                if (promo.length() == 1 && promo.charAt(0) == m.promotion) { found = m; break; }
            } else if (promo.isEmpty()) { found = m; break; }
        }
        if (found == null) throw new GameException("这一步不符合走子规则");
        State n = applyRaw(s, found);
        char opp = n.turn;
        n.check = inCheckBoard(n.board, opp) ? opp : 0;
        List<CMove> oppMoves = genLegal(n);
        if (oppMoves.isEmpty()) {
            n.over = true;
            if (n.check != 0) { n.winner = s.turn; n.reason = "将死"; }
            else { n.winner = 0; n.reason = "逼和（无子可动）"; }
        } else {
            String key = posKey(n);
            int cnt = (n.posCounts.containsKey(key) ? n.posCounts.get(key) : 0) + 1;
            n.posCounts.put(key, cnt);
            if (cnt >= 3) { n.over = true; n.winner = 0; n.reason = "三次重复局面，和棋"; }
            else if (n.halfmove >= 100) { n.over = true; n.winner = 0; n.reason = "50 回合规则，和棋"; }
            else if (insufficient(n.board)) { n.over = true; n.winner = 0; n.reason = "子力不足，和棋"; }
        }
        return n;
    }

    // ---------- AI ----------
    private static int eval(String[][] b, char aiColor) {
        int score = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                String p = b[r][c];
                if (p == null) continue;
                char t = p.charAt(1);
                int v = VAL[t];
                if (t == 'P') v += (p.charAt(0) == 'w' ? (6 - r) : (r - 1)) * 8;
                else if (t == 'N' || t == 'B') v += (3 - Math.abs(c - 3.5) + 3 - Math.abs(r - 3.5)) * 4;
                else if (t == 'R' || t == 'Q') v += (3 - Math.abs(c - 3.5)) * 2;
                score += p.charAt(0) == aiColor ? v : -v;
            }
        }
        return score;
    }

    private static int orderScore(String[][] b, CMove m) {
        String target = m.enPassant ? b[m.fr][m.tc] : b[m.tr][m.tc];
        String mover = b[m.fr][m.fc];
        int s = 0;
        if (target != null) s += VAL[target.charAt(1)] * 10 - VAL[mover.charAt(1)];
        if (m.promotion != 0) s += 800;
        if (m.castle != 0) s += 60;
        return s;
    }

    private static class Ctx {
        long deadline;
        int nodes;
        boolean timeout;
    }

    private static int search(State s, int depth, int alpha, int beta, char aiColor, Ctx ctx) {
        if ((ctx.nodes++ & 31) == 0 && System.currentTimeMillis() > ctx.deadline) { ctx.timeout = true; return 0; }
        List<CMove> moves = genLegal(s);
        if (moves.isEmpty()) {
            if (inCheckBoard(s.board, s.turn)) return s.turn == aiColor ? -(MATE + depth) : (MATE + depth);
            return 0;
        }
        if (depth <= 0) return eval(s.board, aiColor);
        moves.sort((a, b) -> orderScore(s.board, b) - orderScore(s.board, a));
        int best = s.turn == aiColor ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (CMove m : moves) {
            State next = applyRaw(s, m);
            int val = search(next, depth - 1, alpha, beta, aiColor, ctx);
            if (ctx.timeout) return (best == Integer.MIN_VALUE || best == Integer.MAX_VALUE) ? val : best;
            if (s.turn == aiColor) {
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
        CMove best;
        List<int[]> scored = new ArrayList<int[]>();
        List<CMove> rootMoves = new ArrayList<CMove>();
    }

    private RootResult rootSearch(State s, char aiColor, int maxDepth, long budget) {
        RootResult res = new RootResult();
        List<CMove> moves = genLegal(s);
        if (moves.isEmpty()) return res;
        moves.sort((a, b) -> orderScore(s.board, b) - orderScore(s.board, a));
        res.rootMoves = moves;
        Ctx ctx = new Ctx();
        ctx.deadline = System.currentTimeMillis() + budget;
        res.best = moves.get(0);
        for (int depth = 1; depth <= maxDepth; depth++) {
            List<int[]> results = new ArrayList<int[]>();
            int bestVal = Integer.MIN_VALUE;
            CMove depthBest = null;
            boolean aborted = false;
            for (int i = 0; i < moves.size(); i++) {
                CMove m = moves.get(i);
                State next = applyRaw(s, m);
                int val = search(next, depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, aiColor, ctx);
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
        int depth = 2; long budget = 200;
        if ("normal".equals(level)) { depth = 3; budget = 900; }
        else if ("hard".equals(level)) { depth = 4; budget = 2400; }
        else if ("hint".equals(level)) { depth = 3; budget = 500; }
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

    private static final String[] PIECE_CN = {"", "", "", "", "", "", "", ""};
    private static String pieceName(String p) {
        if (p == null) return "棋子";
        char t = p.charAt(1);
        if (t == 'K') return "王";
        if (t == 'Q') return "后";
        if (t == 'R') return "车";
        if (t == 'B') return "象";
        if (t == 'N') return "马";
        if (t == 'P') return "兵";
        return "棋子";
    }
    private static String sq(int r, int c) {
        return "" + (char) ('a' + c) + (char) ('0' + (8 - r));
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        State s = (State) o;
        int[] from = rc(mv.get("from")), to = rc(mv.get("to"));
        if (from[0] < 0) return "";
        String p = s.board[from[0]][from[1]];
        String promo = Json.str(Json.asMap(mv).get("promotion"), "");
        String label = pieceName(p) + " " + sq(from[0], from[1]) + "→" + sq(to[0], to[1]);
        if (!promo.isEmpty()) label += "=" + pieceName("w" + promo);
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
        for (int r = 0; r < 8; r++) {
            if (r > 0) sb.append(',');
            sb.append('[');
            for (int c = 0; c < 8; c++) {
                if (c > 0) sb.append(',');
                if (s.board[r][c] == null) sb.append("null"); else sb.append('"').append(s.board[r][c]).append('"');
            }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"check\":").append(s.check == 0 ? "null" : "\"" + s.check + "\"");
        sb.append(",\"castling\":{\"wK\":").append(s.cwK).append(",\"wQ\":").append(s.cwQ)
          .append(",\"bK\":").append(s.cbK).append(",\"bQ\":").append(s.cbQ).append('}');
        sb.append(",\"ep\":");
        if (s.epR < 0) sb.append("null"); else sb.append('[').append(s.epR).append(',').append(s.epC).append(']');
        sb.append(",\"halfmove\":").append(s.halfmove).append(",\"fullmove\":").append(s.fullmove);
        sb.append(",\"count\":").append(s.count);
        sb.append(",\"lastMove\":");
        if (s.last == null) sb.append("null");
        else {
            sb.append("{\"from\":[").append(s.last.fr).append(',').append(s.last.fc).append("],\"to\":[")
              .append(s.last.tr).append(',').append(s.last.tc).append(']');
            if (s.last.promotion != 0) sb.append(",\"promotion\":\"").append(s.last.promotion).append('"');
            if (s.last.castle != 0) sb.append(",\"castle\":\"").append(s.last.castle).append('"');
            if (s.last.enPassant) sb.append(",\"enPassant\":true");
            sb.append('}');
        }
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }

    @Override public String[][] boardGrid(Object o) {
        String[][] b = ((State) o).board;
        String[][] out = new String[b.length][];
        for (int r = 0; r < b.length; r++) out[r] = b[r].clone();
        return out;
    }
}
