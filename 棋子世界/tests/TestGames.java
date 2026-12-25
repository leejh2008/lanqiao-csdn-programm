import java.util.List;
import java.util.Map;

import qizishijie.core.Game;
import qizishijie.core.Games;
import qizishijie.core.Json;

/** 规则引擎冒烟测试：java -cp classes TestGames */
public class TestGames {
    static int fails = 0;
    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) fails++;
    }

    public static void main(String[] args) throws Exception {
        testGomoku();
        testXiangqi();
        testXiangqiLongCheck();
        testChess();
        testGo();
        testDraughts();
        System.out.println(fails == 0 ? "ALL PASS" : ("FAILS=" + fails));
        if (fails > 0) System.exit(1);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> mv(Object... kv) {
        Map<String, Object> m = new java.util.LinkedHashMap<String, Object>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    static void testGomoku() throws Exception {
        Game g = Games.byId("gomoku");
        Object s = g.createState();
        int[][] pts = {{7, 7}, {0, 0}, {7, 8}, {0, 1}, {7, 9}, {0, 2}, {7, 10}, {0, 3}, {7, 11}};
        for (int[] p : pts) s = g.applyMove(s, mv("x", p[0], "y", p[1]));
        check("gomoku 五连判胜", g.isOver(s) && "b".equals(g.winner(s)) && "五连".equals(g.reason(s)));
        // 重复落子被拒
        boolean rejected = false;
        try { g.applyMove(s, mv("x", 7, "y", 7)); } catch (Exception e) { rejected = true; }
        check("gomoku 已结束拒绝落子", rejected);
        Object s2 = g.createState();
        Map<String, Object> h = g.hint(s2, "b");
        check("gomoku 空盘提示天元", h != null && Json.num(h.get("x"), -1) == 7 && Json.num(h.get("y"), -1) == 7);
        long t0 = System.currentTimeMillis();
        Object s3 = g.createState();
        s3 = g.applyMove(s3, mv("x", 7, "y", 7));
        s3 = g.applyMove(s3, mv("x", 7, "y", 8));
        Map<String, Object> ai = g.aiMove(s3, "b", "hard");
        check("gomoku AI 返回合法点", ai != null);
        System.out.println("  gomoku ai ms=" + (System.currentTimeMillis() - t0));
    }

    static void testXiangqi() throws Exception {
        Game g = Games.byId("xiangqi");
        Object s = g.createState();
        int initial = g.legalMoves(s).size();
        check("xiangqi 初始着法 44 (实际 " + initial + ")", initial == 44);
        // 红炮二平五：from (7,7) -> (7,4)
        Object s1 = g.applyMove(s, mv("from", new int[]{7, 7}, "to", new int[]{7, 4}));
        check("xiangqi 炮平五合法", !g.isOver(s1) && "b".equals(g.turn(s1)));
        // 黑马 8 进 7: (0,7)->(2,6)
        Object s2 = g.applyMove(s1, mv("from", new int[]{0, 7}, "to", new int[]{2, 6}));
        check("xiangqi 马走日合法", "r".equals(g.turn(s2)));
        // 非法：红车穿子
        boolean bad = false;
        try { g.applyMove(s2, mv("from", new int[]{9, 0}, "to", new int[]{5, 0})); } catch (Exception e) { bad = true; }
        check("xiangqi 车被挡住不能走", bad);
        // 将帅照面：把黑将和红帅之间清空不可行，改测 AI
        long t0 = System.currentTimeMillis();
        Map<String, Object> ai = g.aiMove(s2, "r", "normal");
        System.out.println("  xiangqi normal ms=" + (System.currentTimeMillis() - t0) + " move=" + Json.stringify(ai));
        check("xiangqi AI 返回着法", ai != null && ai.containsKey("from"));
        // 快速对弈 30 步不崩
        Object cur = s2;
        for (int i = 0; i < 30 && !g.isOver(cur); i++) {
            List<Map<String, Object>> ms = g.legalMoves(cur);
            cur = g.applyMove(cur, ms.get(i % ms.size()));
        }
        check("xiangqi 连续走子不崩", true);
    }

    /** 象棋长将：同一方连续长将循环第 3 次警告、第 5 次判负；普通三次重复仍判和。 */
    static void testXiangqiLongCheck() throws Exception {
        Game g = Games.byId("xiangqi");
        qizishijie.games.Xiangqi.State st = (qizishijie.games.Xiangqi.State) g.createState();
        for (int r = 0; r < 10; r++) for (int c = 0; c < 9; c++) st.board[r][c] = null;
        st.board[0][4] = "bK"; st.board[0][0] = "rR"; st.board[9][4] = "rK"; st.board[5][4] = "rP";
        st.turn = 'b';
        Object cur = st;
        int warns = 0, moves = 0;
        boolean warnedAt3 = false;
        for (int i = 0; i < 30 && !g.isOver(cur); i++) {
            // 黑将 (0,4)<->(1,4)，红车 (0,0)<->(1,0) 每步横将
            cur = g.applyMove(cur, mv("from", new int[]{i % 2, 4}, "to", new int[]{(i + 1) % 2, 4}));
            moves++;
            if (g.isOver(cur)) break;
            cur = g.applyMove(cur, mv("from", new int[]{i % 2, 0}, "to", new int[]{(i + 1) % 2, 0}));
            moves++;
            List<Map<String, Object>> alerts = g.stepAlerts(cur);
            if (!alerts.isEmpty()) {
                warns++;
                String js = g.stateJson(cur);
                if (js.contains("\"count\":3") && js.contains("\"warn\":true") && "r".equals(alerts.get(0).get("color"))) warnedAt3 = true;
            }
        }
        check("xiangqi 长将 3 次触发警告（" + moves + " 步）", warns == 1 && warnedAt3);
        check("xiangqi 长将 5 次判负（" + g.reason(cur) + "）",
                g.isOver(cur) && "b".equals(g.winner(cur)) && g.reason(cur) != null && g.reason(cur).contains("长将"));

        // 非长将的来回重复：三次重复判和
        qizishijie.games.Xiangqi.State t = (qizishijie.games.Xiangqi.State) g.createState();
        for (int r = 0; r < 10; r++) for (int c = 0; c < 9; c++) t.board[r][c] = null;
        t.board[0][4] = "bK"; t.board[9][4] = "rK"; t.board[5][4] = "rP";
        t.board[5][0] = "rR"; t.board[4][0] = "bR";
        t.turn = 'r';
        Object c2 = t;
        for (int i = 0; i < 30 && !g.isOver(c2); i++) {
            int a = (i / 2) % 2, b = (a + 1) % 2;
            if ("r".equals(g.turn(c2))) c2 = g.applyMove(c2, mv("from", new int[]{5, a}, "to", new int[]{5, b}));
            else c2 = g.applyMove(c2, mv("from", new int[]{4, a}, "to", new int[]{4, b}));
        }
        check("xiangqi 普通三次重复判和", g.isOver(c2) && g.winner(c2) == null && g.reason(c2) != null && g.reason(c2).contains("三次重复"));
    }

    static int perft(Game g, Object s, int depth) throws Exception {
        if (depth == 0) return 1;
        int total = 0;
        List<Map<String, Object>> ms = g.legalMoves(s);
        for (Map<String, Object> m : ms) {
            total += perft(g, g.applyMove(s, m), depth - 1);
        }
        return total;
    }

    static void testChess() throws Exception {
        Game g = Games.byId("chess");
        Object s = g.createState();
        check("chess perft(1)=20", perft(g, s, 1) == 20);
        check("chess perft(2)=400", perft(g, s, 2) == 400);
        long t0 = System.currentTimeMillis();
        int p3 = perft(g, s, 3);
        System.out.println("  chess perft(3)=" + p3 + " ms=" + (System.currentTimeMillis() - t0));
        check("chess perft(3)=8902", p3 == 8902);
        // 升变：白兵从 (6,0) 到 (1,0)? 简单构造：直接测试王车易位前合法着法包含易位
        Map<String, Object> e4 = mv("from", new int[]{6, 4}, "to", new int[]{4, 4});
        Object s1 = g.applyMove(s, e4);
        Map<String, Object> e5 = mv("from", new int[]{1, 4}, "to", new int[]{3, 4});
        Object s2 = g.applyMove(s1, e5);
        Map<String, Object> nf3 = mv("from", new int[]{7, 6}, "to", new int[]{5, 5});
        Object s3 = g.applyMove(s2, nf3);
        Map<String, Object> nc6 = mv("from", new int[]{0, 1}, "to", new int[]{2, 2});
        Object s4 = g.applyMove(s3, nc6);
        Map<String, Object> bf1 = mv("from", new int[]{7, 5}, "to", new int[]{4, 2});
        Object s5 = g.applyMove(s4, bf1);
        Map<String, Object> nf6 = mv("from", new int[]{0, 6}, "to", new int[]{2, 5});
        Object s6 = g.applyMove(s5, nf6);
        Map<String, Object> castle = mv("from", new int[]{7, 4}, "to", new int[]{7, 6});
        Object s7 = g.applyMove(s6, castle);
        String js = g.stateJson(s7);
        check("chess 王车易位", js.contains("\"lastMove\":{\"from\":[7,4],\"to\":[7,6],\"castle\":\"K\"}") && js.contains("\"g1\"") == false && js.indexOf("\"wR\"") > 0);
        long t1 = System.currentTimeMillis();
        Map<String, Object> ai = g.aiMove(s7, "b", "normal");
        System.out.println("  chess normal ms=" + (System.currentTimeMillis() - t1) + " move=" + Json.stringify(ai));
        check("chess AI 返回着法", ai != null);
    }

    static void testGo() throws Exception {
        Game g = Games.byId("go");
        Object s = g.createState();
        check("go 空盘提示返回坐标", g.hint(s, "b") != null);
        // 构造吃子：手工改棋盘不方便，直接摆子
        qizishijie.games.Go.State st = (qizishijie.games.Go.State) g.createState();
        st.board[3][3] = 1; st.board[3][4] = 1; st.board[3][5] = 1; st.board[2][4] = 1; // 白子 (4,4) 被围，只差 (4,4)? 白子气在 (4,4) 下方
        st.board[4][3] = 1; st.board[4][5] = 1; st.board[3][4] = 1;
        st.board[4][4] = 2; // 白子，唯一气在 (x=4,y=5)
        // 在 (4,5) 周围放白子，使黑提子后只有一口气，形成打劫
        st.board[5][3] = 2; st.board[5][5] = 2; st.board[6][4] = 2;
        st.turn = 'b';
        st.moveCount = 10;
        Object cap = g.applyMove(st, mv("x", 4, "y", 5));
        String js = g.stateJson(cap);
        check("go 提子生效", js.contains("\"captures\":{\"b\":1,\"w\":0}") && js.contains("\"ko\":[4,4]"));
        // 打劫：白不能立即回提 (4,4)
        boolean koRejected = false;
        try { g.applyMove(cap, mv("x", 4, "y", 4)); } catch (Exception e) { koRejected = true; }
        check("go 打劫禁着", koRejected);
        // 自杀禁着：黑下 (0,0) 周围被白包围
        qizishijie.games.Go.State st2 = (qizishijie.games.Go.State) g.createState();
        st2.board[0][1] = 2; st2.board[1][0] = 2; st2.moveCount = 5;
        boolean suicide = false;
        try { g.applyMove(st2, mv("x", 0, "y", 0)); } catch (Exception e) { suicide = true; }
        check("go 禁入点（自杀）", suicide);
        // 两次停一手终局
        Object p1 = g.applyMove(s, mv("pass", true));
        Object p2 = g.applyMove(p1, mv("pass", true));
        String js2 = g.stateJson(p2);
        check("go 双停终局并数子", js2.contains("\"over\":true") && js2.contains("\"score\":{\"b\":0.0,\"w\":7.5}"));
        long t0 = System.currentTimeMillis();
        Object s3 = g.applyMove(s, mv("x", 3, "y", 3));
        s3 = g.applyMove(s3, mv("x", 15, "y", 15));
        s3 = g.applyMove(s3, mv("x", 3, "y", 4));
        s3 = g.applyMove(s3, mv("x", 15, "y", 14));
        Map<String, Object> ai = g.aiMove(s3, "b", "normal");
        System.out.println("  go normal ms=" + (System.currentTimeMillis() - t0) + " move=" + Json.stringify(ai));
        check("go AI 返回落点", ai != null);
    }

    static void testDraughts() throws Exception {
        Game g = Games.byId("draughts");
        Object s = g.createState();
        int init = g.legalMoves(s).size();
        check("draughts 初始着法 7 (实际 " + init + ")", init == 7);
        // 黑兵 (2,1) -> (3,0)
        Object s1 = g.applyMove(s, mv("from", new int[]{2, 1}, "path", new Object[]{new int[]{3, 0}}));
        check("draughts 普通走子", "w".equals(g.turn(s1)));
        // 白兵 (5,2) -> (4,1)
        Object s2 = g.applyMove(s1, mv("from", new int[]{5, 2}, "path", new Object[]{new int[]{4, 1}}));
        // 黑兵 (3,0) 跳吃 (4,1) 到 (5,2)
        Object s4 = g.applyMove(s2, mv("from", new int[]{3, 0}, "path", new Object[]{new int[]{5, 2}}));
        String js = g.stateJson(s4);
        check("draughts 跳吃生效", js.contains("\"captures\":[[4,1]]"));
        // 强制吃子：构造有吃子时不能普通走
        qizishijie.games.Draughts.State st = (qizishijie.games.Draughts.State) g.createState();
        // 清空后摆一个局面：黑兵 (2,1)，白兵 (3,2)，黑必须跳吃
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) st.board[r][c] = 0;
        st.board[2][1] = 'b'; st.board[3][2] = 'w'; st.board[6][1] = 'w'; st.turn = 'b';
        List<Map<String, Object>> ms = g.legalMoves(st);
        check("draughts 吃子必吃", ms.size() == 1 && ((List<Object>) ms.get(0).get("path")).size() == 1 && Json.stringify(ms.get(0).get("path")).equals("[[4,3]]"));
        // 升王：黑兵 (6,1) 走到 (7,0) 升王
        qizishijie.games.Draughts.State st2 = (qizishijie.games.Draughts.State) g.createState();
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) st2.board[r][c] = 0;
        st2.board[6][1] = 'b'; st2.board[5][2] = 'w'; st2.turn = 'b';
        // 有吃子 (6,1) 跳 (5,2) 到 (4,3)，不是升王；改无吃子
        st2.board[5][2] = 0; st2.board[5][4] = 'w'; st2.board[4][5] = 'w'; // 让白有子但不挡
        st2.board[5][4] = 0; st2.board[4][5] = 0;
        st2.board[6][1] = 'b'; st2.turn = 'b';
        Object up = g.applyMove(st2, mv("from", new int[]{6, 1}, "path", new Object[]{new int[]{7, 0}}));
        String js2 = g.stateJson(up);
        check("draughts 到底线升王", js2.contains("\"promoted\":true"));
        long t0 = System.currentTimeMillis();
        Map<String, Object> ai = g.aiMove(s4, "w", "normal");
        System.out.println("  draughts normal ms=" + (System.currentTimeMillis() - t0) + " move=" + Json.stringify(ai));
        check("draughts AI 返回着法", ai != null);
    }
}
