package qizishijie.games;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;

/**
 * 中国军棋（二人明棋）：5 列 × 12 行，红方在下（第 6-11 行）、黑方在上（第 0-5 行），红先。
 * 双方各 25 枚棋子摆满除 5 个行营外的全部兵站：司令 / 军长 / 师长×2 / 旅长×2 / 团长×2 / 营长×2 /
 * 连长×3 / 排长×3 / 工兵×3 / 地雷×3 / 炸弹×2 / 军旗×1。
 * 规则要点：
 * - 普通位置每步走相邻一格（上下左右）；行营内的棋子不可被攻击，行营本身不可通行铁路；
 * - 铁路（第 1/5/6/10 行与第 0/2/4 列，遇行营断开）上可沿直线任意距离滑行；工兵在铁路上可任意拐弯；
 * - 进入大本营的棋子不能再移动；地雷、军旗不可移动；
 * - 大吃小、同级同归于尽；炸弹与任何棋子相遇同归于尽；地雷只能被工兵挖掉，其余棋子碰雷同归于尽；
 * - 夺得对方军旗即胜；对方无子可动亦胜；连续 200 半回合无吃子判和。
 * 本版为「明棋」：双方棋子均可见，位置由系统固定摆放（红黑镜像）。
 */
public class Junqi extends Game {
    public static final int ROWS = 12, COLS = 5;
    private final Random rnd = new Random();

    public static class State {
        /** board[r][c] 为 null 或 "rS" 这类两字符串（首字符为颜色）。 */
        public String[][] board = new String[ROWS][COLS];
        public char turn = 'r';
        public int lastFromR = -1, lastFromC = -1, lastToR = -1, lastToC = -1;
        public char lastColor = 0;
        public int idle = 0;
        public boolean over = false;
        public char winner = 0;
        public String reason = null;
    }

    // ---------- 棋盘固定属性 ----------
    /** 行营：红方半场 (7,1)(7,3)(8,2)(9,1)(9,3)，黑方镜像。 */
    public static boolean isCamp(int r, int c) {
        return (r == 2 || r == 4 || r == 7 || r == 9) && (c == 1 || c == 3) || (r == 3 || r == 8) && c == 2;
    }
    /** 大本营：红 (11,1)(11,3)，黑 (0,1)(0,3)。 */
    public static boolean isHQ(int r, int c) {
        return (r == 0 || r == 11) && (c == 1 || c == 3);
    }
    /** 铁路格：第 1/5/6/10 行整行，第 0/2/4 列整列，行营格不是铁路（把铁路截断）。 */
    public static boolean isRail(int r, int c) {
        if (isCamp(r, c)) return false;
        return r == 1 || r == 5 || r == 6 || r == 10 || c == 0 || c == 2 || c == 4;
    }
    public static boolean isRailRow(int r) { return r == 1 || r == 5 || r == 6 || r == 10; }
    public static boolean isRailCol(int c) { return c == 0 || c == 2 || c == 4; }

    /** 等级：司令 9 … 工兵 1；炸弹 / 地雷 / 军旗返回 0。 */
    public static int rank(char type) {
        switch (type) {
            case 'S': return 9;
            case 'J': return 8;
            case 'Z': return 7;
            case 'L': return 6;
            case 'T': return 5;
            case 'Y': return 4;
            case 'N': return 3;
            case 'P': return 2;
            case 'G': return 1;
            default: return 0;
        }
    }
    public static boolean movable(String p) {
        if (p == null) return false;
        char t = p.charAt(1);
        return t != 'D' && t != 'Q';
    }

    @Override public String id() { return "junqi"; }
    @Override public String name() { return "中国军棋"; }
    @Override public String firstColor() { return "r"; }
    @Override public String secondColor() { return "b"; }

    @Override public Object createState() {
        State s = new State();
        // 红方布局（第 6 行是前线，第 11 行是底线；兵站全满，行营留空）
        String[][] redLayout = {
            {"rP", "rP", "rG", "rG", "rG"},   // r=6
            {"rN", null, "rN", null, "rP"},   // r=7
            {"rT", "rY", null, "rY", "rN"},   // r=8
            {"rL", null, "rL", null, "rT"},   // r=9
            {"rB", "rZ", "rB", "rZ", "rJ"},   // r=10
            {"rD", "rQ", "rD", "rS", "rD"}    // r=11（c1 / c3 为大本营）
        };
        for (int r = 0; r < 6; r++) {
            for (int c = 0; c < COLS; c++) {
                String cell = redLayout[r][c];
                s.board[6 + r][c] = cell;
                s.board[5 - r][c] = cell == null ? null : "b" + cell.charAt(1);
            }
        }
        return s;
    }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int r = 0; r < ROWS; r++) n.board[r] = s.board[r].clone();
        n.turn = s.turn; n.lastFromR = s.lastFromR; n.lastFromC = s.lastFromC;
        n.lastToR = s.lastToR; n.lastToC = s.lastToC; n.lastColor = s.lastColor;
        n.idle = s.idle; n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static char other(char c) { return c == 'r' ? 'b' : 'r'; }
    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static boolean in(int r, int c) { return r >= 0 && r < ROWS && c >= 0 && c < COLS; }

    /** 单枚棋子从 (r,c) 出发可到达的空格 / 可攻击目标（以 [toR,toC] 列表返回）。 */
    private List<int[]> pieceMoves(String[][] b, int r, int c) {
        List<int[]> out = new ArrayList<int[]>();
        String p = b[r][c];
        if (p == null || !movable(p)) return out;
        if (isHQ(r, c)) return out;
        char color = p.charAt(0), type = p.charAt(1);
        boolean sapper = type == 'G';
        // 正常一步：相邻四格
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] d : dirs) {
            int nr = r + d[0], nc = c + d[1];
            if (in(nr, nc) && canLand(b, nr, nc, color)) out.add(new int[]{nr, nc});
        }
        if (isRail(r, c)) {
            if (sapper) {
                // 工兵：沿铁路网 BFS，可拐弯；遇到棋子可吃但不可穿过
                boolean[][] seen = new boolean[ROWS][COLS];
                List<int[]> queue = new ArrayList<int[]>();
                queue.add(new int[]{r, c});
                seen[r][c] = true;
                int head = 0;
                while (head < queue.size()) {
                    int[] cur = queue.get(head++);
                    for (int[] d : dirs) {
                        int nr = cur[0] + d[0], nc = cur[1] + d[1];
                        if (!in(nr, nc) || seen[nr][nc] || !isRail(nr, nc)) continue;
                        seen[nr][nc] = true;
                        if (b[nr][nc] == null) {
                            out.add(new int[]{nr, nc});
                            queue.add(new int[]{nr, nc});
                        } else if (canLand(b, nr, nc, color)) {
                            out.add(new int[]{nr, nc});
                        }
                    }
                }
            } else {
                // 普通棋子：只沿直线滑行
                for (int[] d : dirs) {
                    boolean horiz = d[0] == 0;
                    if (horiz && !isRailRow(r)) continue;
                    if (!horiz && !isRailCol(c)) continue;
                    int nr = r + d[0], nc = c + d[1];
                    while (in(nr, nc) && isRail(nr, nc)) {
                        if (b[nr][nc] == null) {
                            out.add(new int[]{nr, nc});
                        } else {
                            if (canLand(b, nr, nc, color)) out.add(new int[]{nr, nc});
                            break;
                        }
                        nr += d[0]; nc += d[1];
                    }
                }
            }
        }
        // 去重（一步与铁路滑行交点可能重复）
        List<int[]> uniq = new ArrayList<int[]>();
        boolean[][] has = new boolean[ROWS][COLS];
        for (int[] m : out) {
            if (has[m[0]][m[1]]) continue;
            has[m[0]][m[1]] = true;
            uniq.add(m);
        }
        return uniq;
    }

    /** 目标格是否可进入 / 可攻击。 */
    private static boolean canLand(String[][] b, int r, int c, char color) {
        String t = b[r][c];
        if (t == null) return true;
        if (t.charAt(0) == color) return false; // 己方棋子
        if (isCamp(r, c)) return false;          // 行营中的棋子不可攻击
        return true;
    }

    private List<int[]> allMoves(State s) {
        List<int[]> out = new ArrayList<int[]>();
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            String p = s.board[r][c];
            if (p == null || p.charAt(0) != s.turn) continue;
            for (int[] to : pieceMoves(s.board, r, c)) out.add(new int[]{r, c, to[0], to[1]});
        }
        return out;
    }

    private static boolean hasAnyMove(State s, char color) {
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            String p = s.board[r][c];
            if (p == null || p.charAt(0) != color) continue;
            if (!movable(p) || isHQ(r, c)) continue;
            if (!new Junqi().pieceMoves(s.board, r, c).isEmpty()) return true;
        }
        return false;
    }

    /** 执行一步（含战斗结算与胜负判定），返回新状态。 */
    private State doMove(State s, int fr, int fc, int tr, int tc) {
        State n = (State) copyState(s);
        char color = s.turn;
        String a = s.board[fr][fc];
        String t = s.board[tr][tc];
        char at = a.charAt(1);
        n.board[fr][fc] = null;
        boolean died = false;
        if (t == null) {
            n.board[tr][tc] = a;
        } else {
            char tt = t.charAt(1);
            if (tt == 'Q') {
                // 夺得军旗，立即获胜
                n.board[tr][tc] = a;
                n.over = true; n.winner = color; n.reason = "夺得对方军旗";
                n.lastFromR = fr; n.lastFromC = fc; n.lastToR = tr; n.lastToC = tc; n.lastColor = color;
                return n;
            } else if (at == 'B' || tt == 'B') {
                died = true; // 炸弹同归于尽
                n.board[tr][tc] = null;
            } else if (tt == 'D') {
                if (at == 'G') {
                    n.board[tr][tc] = a; // 工兵挖雷
                    died = true;
                } else {
                    died = true; // 碰雷同归于尽
                    n.board[tr][tc] = null;
                }
            } else {
                int ra = rank(at), rt = rank(tt);
                if (ra > rt) {
                    n.board[tr][tc] = a;
                    died = true;
                } else if (ra < rt) {
                    died = true; // 攻方阵亡，守方留在原地
                } else {
                    died = true;
                    n.board[tr][tc] = null; // 同级同归于尽
                }
            }
        }
        n.lastFromR = fr; n.lastFromC = fc; n.lastToR = tr; n.lastToC = tc; n.lastColor = color;
        if (died) n.idle = 0; else n.idle++;
        n.turn = other(color);
        // 对方无子可动 → 胜
        if (!hasAnyMove(n, n.turn)) {
            n.over = true; n.winner = color; n.reason = "对方无子可动";
            return n;
        }
        if (n.idle >= 200) {
            n.over = true; n.winner = 0; n.reason = "长时间无吃子，判和";
        }
        return n;
    }

    private static Map<String, Object> moveJson(int fr, int fc, int tr, int tc) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("from", new int[]{fr, fc});
        m.put("to", new int[]{tr, tc});
        return m;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        State s = (State) o;
        if (s.over) return new ArrayList<Map<String, Object>>();
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (int[] m : allMoves(s)) out.add(moveJson(m[0], m[1], m[2], m[3]));
        return out;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int[] from = rc(mv.get("from"));
        int[] to = rc(mv.get("to"));
        if (from[0] < 0 || from[1] < 0 || to[0] < 0 || to[1] < 0) throw new GameException("着法无效");
        if (!in(from[0], from[1]) || !in(to[0], to[1])) throw new GameException("着法无效");
        String p = s.board[from[0]][from[1]];
        if (p == null || p.charAt(0) != s.turn) throw new GameException("请选择己方棋子");
        boolean ok = false;
        for (int[] m : pieceMoves(s.board, from[0], from[1])) {
            if (m[0] == to[0] && m[1] == to[1]) { ok = true; break; }
        }
        if (!ok) throw new GameException("这枚棋子走不到那里");
        return doMove(s, from[0], from[1], to[0], to[1]);
    }

    // ---------- AI ----------
    private static int pieceValue(char t) {
        switch (t) {
            case 'S': return 110;
            case 'J': return 88;
            case 'Z': return 66;
            case 'L': return 52;
            case 'T': return 40;
            case 'Y': return 30;
            case 'N': return 22;
            case 'P': return 14;
            case 'G': return 20;
            case 'B': return 56;
            case 'D': return 26;
            default: return 0; // 军旗不计分，被夺即负
        }
    }

    private static int evalFor(State s, char me) {
        char opp = other(me);
        int score = 0;
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            String p = s.board[r][c];
            if (p == null) continue;
            int v = pieceValue(p.charAt(1));
            if (p.charAt(0) == me) {
                // 前进奖励：红方越靠上（r 小）越好，黑方相反
                int adv = me == 'r' ? (11 - r) : r;
                score += v + adv * (v >= 20 ? 1 : 0);
            } else {
                int adv = opp == 'r' ? (11 - r) : r;
                score -= v + adv * (v >= 20 ? 1 : 0);
            }
        }
        return score;
    }

    private static class TimeUp extends RuntimeException {}

    private int search(State s, char p, int depth, int alpha, int beta, long deadline) {
        if (s.over) {
            if (s.winner == 0) return 0;
            return s.winner == p ? 300000 + depth * 100 : -300000 - depth * 100;
        }
        if (depth <= 0) return evalFor(s, p);
        if (System.currentTimeMillis() > deadline) throw new TimeUp();
        List<int[]> moves = orderMoves(s, allMoves(s));
        if (moves.isEmpty()) return -300000;
        char opp = other(p);
        int best = Integer.MIN_VALUE;
        int tried = 0;
        int limit = depth >= 3 ? 16 : 26;
        for (int[] m : moves) {
            State n = doMove(s, m[0], m[1], m[2], m[3]);
            int v = -search(n, opp, depth - 1, -beta, -alpha, deadline);
            if (v > best) best = v;
            if (best > alpha) alpha = best;
            if (alpha >= beta) break;
            if (++tried >= limit) break;
        }
        return best == Integer.MIN_VALUE ? evalFor(s, p) : best;
    }

    /** 着法排序：吃大子 / 夺旗 / 工兵挖雷优先，其余靠随机 + 前进。 */
    private List<int[]> orderMoves(final State s, List<int[]> moves) {
        List<int[]> list = new ArrayList<int[]>(moves);
        final Map<Integer, Integer> sc = new HashMap<Integer, Integer>();
        final Random r = new Random(17);
        for (int[] m : list) {
            String a = s.board[m[0]][m[1]], t = s.board[m[2]][m[3]];
            int v = 0;
            if (t != null) {
                char at = a.charAt(1), tt = t.charAt(1);
                if (tt == 'Q') v = 9000;
                else if (at == 'B' || tt == 'B') v = pieceValue(tt) - pieceValue(at) + 30;
                else if (tt == 'D') v = at == 'G' ? 200 : (10 - pieceValue(at));
                else {
                    int ra = rank(at), rt = rank(tt);
                    if (ra > rt) v = pieceValue(tt);
                    else if (ra == rt) v = 5;
                    else v = -(pieceValue(at) / 2);
                }
            } else {
                int adv = s.turn == 'r' ? m[0] - m[2] : m[2] - m[0];
                v = adv * 2 + r.nextInt(3);
            }
            sc.put(m[0] * 6000 + m[1] * 600 + m[2] * 20 + m[3], v);
        }
        java.util.Collections.sort(list, new java.util.Comparator<int[]>() {
            public int compare(int[] x, int[] y) {
                int vx = sc.get(x[0] * 6000 + x[1] * 600 + x[2] * 20 + x[3]);
                int vy = sc.get(y[0] * 6000 + y[1] * 600 + y[2] * 20 + y[3]);
                return vy - vx;
            }
        });
        return list;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        char me = color.charAt(0);
        List<int[]> all = allMoves(s);
        if (all.isEmpty()) return null;
        if ("easy".equals(level)) {
            // 简单：有吃子机会 40% 会吃，否则随机走
            List<int[]> caps = new ArrayList<int[]>();
            for (int[] m : all) if (s.board[m[2]][m[3]] != null) caps.add(m);
            int[] pick;
            if (!caps.isEmpty() && rnd.nextInt(100) < 45) pick = caps.get(rnd.nextInt(caps.size()));
            else pick = all.get(rnd.nextInt(all.size()));
            return moveJson(pick[0], pick[1], pick[2], pick[3]);
        }
        // 起手 / 可夺旗直接走
        for (int[] m : all) {
            String t = s.board[m[2]][m[3]];
            if (t != null && t.charAt(1) == 'Q') return moveJson(m[0], m[1], m[2], m[3]);
        }
        int depth = "hard".equals(level) ? 3 : 2;
        long deadline = System.currentTimeMillis() + ("hard".equals(level) ? 850 : 300);
        List<int[]> ordered = orderMoves(s, all);
        int[] best = null;
        int bestV = Integer.MIN_VALUE;
        int tried = 0;
        int rootLimit = "hard".equals(level) ? 20 : 14;
        try {
            for (int[] m : ordered) {
                State n = doMove(s, m[0], m[1], m[2], m[3]);
                int v = -search(n, other(me), depth - 1, Integer.MIN_VALUE, Integer.MAX_VALUE, deadline);
                if (v > bestV) { bestV = v; best = m; }
                if (++tried >= rootLimit) break;
            }
        } catch (TimeUp e) {
            // 超时用已算出的最优
        }
        if (best == null) best = ordered.get(0);
        if ("normal".equals(level) && rnd.nextInt(100) < 15) best = all.get(rnd.nextInt(all.size()));
        return moveJson(best[0], best[1], best[2], best[3]);
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "normal");
    }

    @Override public String[][] boardGrid(Object o) { return ((State) o).board; }

    private static final Map<Character, String> NAME = new LinkedHashMap<Character, String>();
    static {
        NAME.put('S', "司令"); NAME.put('J', "军长"); NAME.put('Z', "师长"); NAME.put('L', "旅长");
        NAME.put('T', "团长"); NAME.put('Y', "营长"); NAME.put('N', "连长"); NAME.put('P', "排长");
        NAME.put('G', "工兵"); NAME.put('B', "炸弹"); NAME.put('D', "地雷"); NAME.put('Q', "军旗");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        State s = (State) o;
        int[] from = rc(mv.get("from")), to = rc(mv.get("to"));
        if (from[0] < 0) return "";
        String a = s.board[from[0]][from[1]];
        String t = s.board[to[0]][to[1]];
        String who = colorLabel(String.valueOf(s.turn));
        String ap = a == null ? "棋子" : NAME.get(a.charAt(1));
        String tgt = "(" + (to[1] + 1) + "," + (to[0] + 1) + ")";
        if (t == null) return who + " " + ap + " (" + (from[1] + 1) + "," + (from[0] + 1) + ") → " + tgt;
        String tp = NAME.get(t.charAt(1));
        return who + " " + ap + " 吃 " + tp + " @ " + tgt;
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
                sb.append(s.board[r][c] == null ? "null" : "\"" + s.board[r][c] + "\"");
            }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"lastMove\":");
        if (s.lastToR < 0) sb.append("null");
        else sb.append("{\"from\":[").append(s.lastFromR).append(',').append(s.lastFromC).append("],\"to\":[")
                 .append(s.lastToR).append(',').append(s.lastToC).append("],\"color\":\"").append(s.lastColor).append("\"}");
        sb.append(",\"idle\":").append(s.idle);
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
