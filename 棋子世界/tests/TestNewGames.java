import java.util.*;
import qizishijie.core.*;
import qizishijie.games.*;

public class TestNewGames {
    static int pass = 0, fail = 0;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (ok) pass++; else fail++; }
    static List<Map<String, Object>> moves(Game g, Object s) { return g.legalMoves(s); }

    public static void main(String[] a) throws Exception {
        testReversi();
        testConnect4();
        testDouShouQi();
        testCnCheckers();
        System.out.println("PASS=" + pass + " FAIL=" + fail);
        if (fail > 0) System.exit(1);
    }

    static void testReversi() throws Exception {
        Game g = new Reversi();
        Object s = g.createState();
        // 初始黑方 4 个合法点
        int cnt = 0;
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
            Map<String, Object> mv = new HashMap<String, Object>();
            mv.put("x", x); mv.put("y", y);
            try { g.applyMove(s, mv); cnt++; } catch (GameException e) {}
        }
        check("reversi 初始黑方可下 4 处", cnt == 4);
        Random rnd = new Random(1);
        s = g.createState();
        int steps = 0; String err = null;
        while (!g.isOver(s) && steps < 200) {
            List<int[]> pts = new ArrayList<int[]>();
            for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
                Map<String, Object> mv = new HashMap<String, Object>(); mv.put("x", x); mv.put("y", y);
                try { g.applyMove(s, mv); pts.add(new int[]{x, y}); } catch (GameException e) {}
            }
            if (pts.isEmpty()) { err = "no moves but not over"; break; }
            int[] p = pts.get(rnd.nextInt(pts.size()));
            Map<String, Object> mv = new HashMap<String, Object>(); mv.put("x", p[0]); mv.put("y", p[1]);
            s = g.applyMove(s, mv);
            steps++;
        }
        check("reversi 随机对局能正常结束 (" + steps + " 步, " + g.reason(s) + ")", err == null && g.isOver(s));
        // AI 返回合法着法
        s = g.createState();
        Map<String, Object> mv = g.aiMove(s, "b", "normal");
        boolean ok = false;
        try { g.applyMove(s, mv); ok = true; } catch (Exception e) {}
        check("reversi AI 落子合法 " + mv, ok);
        // 跳过逻辑：构造黑方无处可下局面？依赖随机对局中出现跳过。检查所有合法走法的棋子颜色不变量
    }

    static void testConnect4() throws Exception {
        Game g = new Connect4();
        Object s = g.createState();
        // 红 0, 黑 0, 红 1, 黑 1, 红 2, 黑 2, 红 3 → 红横四连
        int[] cols = {0, 0, 1, 1, 2, 2, 3};
        for (int c : cols) {
            Map<String, Object> mv = new HashMap<String, Object>(); mv.put("col", c);
            s = g.applyMove(s, mv);
        }
        check("connect4 横向四连判红胜", g.isOver(s) && "r".equals(g.winner(s)));
        // 满列非法
        s = g.createState();
        for (int i = 0; i < 6; i++) {
            Map<String, Object> mv = new HashMap<String, Object>(); mv.put("col", 0);
            s = g.applyMove(s, mv);
        }
        boolean fullErr = false;
        try { Map<String, Object> mv = new HashMap<String, Object>(); mv.put("col", 0); g.applyMove(s, mv); } catch (GameException e) { fullErr = true; }
        check("connect4 满列拒绝落子", fullErr);
        // 随机整局 + 三档 AI
        for (String lv : new String[]{"easy", "normal", "hard"}) {
            s = g.createState();
            Map<String, Object> mv = g.aiMove(s, "r", lv);
            boolean ok = false;
            try { g.applyMove(s, mv); ok = true; } catch (Exception e) {}
            check("connect4 AI(" + lv + ") 落子合法 " + mv, ok);
        }
        long t0 = System.currentTimeMillis();
        s = g.createState();
        Random rnd = new Random(2);
        for (int i = 0; i < 9; i++) {
            Map<String, Object> mv = new HashMap<String, Object>(); mv.put("col", rnd.nextInt(7));
            try { s = g.applyMove(s, mv); } catch (Exception e) { break; }
        }
        long t1 = System.currentTimeMillis();
        Map<String, Object> mv = g.aiMove(s, g.turn(s), "hard");
        long t2 = System.currentTimeMillis();
        check("connect4 hard 思考耗时 " + (t2 - t1) + "ms < 2000", t2 - t1 < 2000 && mv != null);
    }

    static void testDouShouQi() throws Exception {
        Game g = new DouShouQi();
        Object s = g.createState();
        int n = 0;
        DouShouQi.State st = (DouShouQi.State) s;
        for (int r = 0; r < 9; r++) for (int c = 0; c < 7; c++) if (st.board[r][c] != null) n++;
        check("doushouqi 初始 16 子", n == 16);
        check("doushouqi 初始红方合法着法 " + moves(g, s).size(), moves(g, s).size() > 8);
        // 鼠吃象、象不能吃鼠
        Object s2 = g.createState();
        DouShouQi.State d = (DouShouQi.State) s2;
        for (int r = 0; r < 9; r++) Arrays.fill(d.board[r], null);
        d.board[5][3] = "r1"; d.board[4][3] = "b8"; d.turn = 'r';
        boolean ratEat = false;
        for (Map<String, Object> m : moves(g, s2)) {
            int[] to = Game.rc(m.get("to"));
            if (to[0] == 4 && to[1] == 3) ratEat = true;
        }
        check("doushouqi 陆地鼠可以吃象", ratEat);
        d.turn = 'b';
        boolean elephantEat = false;
        for (Map<String, Object> m : moves(g, s2)) {
            int[] to = Game.rc(m.get("to"));
            if (to[0] == 5 && to[1] == 3) elephantEat = true;
        }
        check("doushouqi 象不能吃鼠", !elephantEat);
        // 陷阱：黑象站在红方陷阱 (8,2)，红鼠在 (7,2) 可吃
        Object s3 = g.createState();
        DouShouQi.State d3 = (DouShouQi.State) s3;
        for (int r = 0; r < 9; r++) Arrays.fill(d3.board[r], null);
        d3.board[7][2] = "r1"; d3.board[8][2] = "b8"; d3.turn = 'r';
        boolean trapEat = false;
        for (Map<String, Object> m : moves(g, s3)) {
            int[] to = Game.rc(m.get("to"));
            if (to[0] == 8 && to[1] == 2) trapEat = true;
        }
        check("doushouqi 陷阱里的敌子任意可吃（鼠吃陷象）", trapEat);
        // 狮跳河：红狮 (6,1) 竖直跳 3 格水到 (2,1)
        Object s4 = g.createState();
        DouShouQi.State d4 = (DouShouQi.State) s4;
        for (int r = 0; r < 9; r++) Arrays.fill(d4.board[r], null);
        d4.board[6][1] = "r7"; d4.turn = 'r';
        boolean jump = false;
        for (Map<String, Object> m : moves(g, s4)) {
            int[] to = Game.rc(m.get("to"));
            if (to[0] == 2 && to[1] == 1) jump = true;
        }
        check("doushouqi 狮竖直跳河到 (2,1)", jump);
        // 河中有鼠挡路
        d4.board[4][1] = "b1";
        boolean blocked = true;
        for (Map<String, Object> m : moves(g, s4)) {
            int[] to = Game.rc(m.get("to"));
            if (to[0] == 2 && to[1] == 1) blocked = false;
        }
        check("doushouqi 河中有鼠时狮不能跳河", blocked);
        // 入对方兽穴：红鼠 (1,3) → (0,3) 黑兽穴 → 红胜
        Object s5 = g.createState();
        DouShouQi.State d5 = (DouShouQi.State) s5;
        for (int r = 0; r < 9; r++) Arrays.fill(d5.board[r], null);
        d5.board[1][3] = "r1"; d5.board[8][3] = null; d5.board[6][0] = "b8"; d5.turn = 'r';
        Map<String, Object> mv5 = new HashMap<String, Object>();
        mv5.put("from", new int[]{1, 3}); mv5.put("to", new int[]{0, 3});
        Object s5b = g.applyMove(s5, mv5);
        check("doushouqi 进入对方兽穴判胜 (" + g.reason(s5b) + ")", g.isOver(s5b) && "r".equals(g.winner(s5b)));
        // 不能进自己兽穴
        Object s6 = g.createState();
        DouShouQi.State d6 = (DouShouQi.State) s6;
        for (int r = 0; r < 9; r++) Arrays.fill(d6.board[r], null);
        d6.board[7][3] = "r1"; d6.board[6][0] = "b8"; d6.turn = 'r';
        boolean selfDen = false;
        for (Map<String, Object> m : moves(g, s6)) {
            int[] to = Game.rc(m.get("to"));
            if (to[0] == 8 && to[1] == 3) selfDen = true;
        }
        check("doushouqi 不能进自己兽穴", !selfDen);
        // 随机对局 + AI
        Random rnd = new Random(4);
        s = g.createState();
        int steps = 0;
        while (!g.isOver(s) && steps < 160) {
            List<Map<String, Object>> ms = moves(g, s);
            if (ms.isEmpty()) break;
            s = g.applyMove(s, ms.get(rnd.nextInt(ms.size())));
            steps++;
        }
        check("doushouqi 随机对局可推进 (" + steps + " 步, over=" + g.isOver(s) + ")", steps > 20);
        for (String lv : new String[]{"easy", "normal", "hard"}) {
            Object st0 = g.createState();
            long t0 = System.currentTimeMillis();
            Map<String, Object> mv = g.aiMove(st0, "r", lv);
            long dt = System.currentTimeMillis() - t0;
            boolean ok = false;
            try { g.applyMove(st0, mv); ok = true; } catch (Exception e) {}
            check("doushouqi AI(" + lv + ") 合法 " + mv + " 耗时 " + dt + "ms", ok && dt < 2500);
        }
    }

    static void testCnCheckers() throws Exception {
        Game g = new CnCheckers();
        Object s = g.createState();
        int ri = 0, bi = 0;
        CnCheckers.State st = (CnCheckers.State) s;
        for (int r = 0; r < 17; r++) for (int c = 0; c < CnCheckers.LEN[r]; c++) {
            if (st.board[r][c] == 'r') ri++;
            if (st.board[r][c] == 'b') bi++;
        }
        check("cncheckers 初始红 10 子黑 10 子 (total 格=" + CnCheckers.TOTAL + ")", ri == 10 && bi == 10 && CnCheckers.TOTAL == 121);
        List<Map<String, Object>> ms = moves(g, s);
        check("cncheckers 初始合法着法 " + ms.size(), ms.size() >= 8);
        // 检查所有合法着法都能被 applyMove 接受
        int okCount = 0;
        for (Map<String, Object> m : ms) {
            try { g.applyMove(s, m); okCount++; } catch (Exception e) {}
        }
        check("cncheckers 全部初始着法都可落子 " + okCount + "/" + ms.size(), okCount == ms.size());
        // 构造连跳：红子在 (10,4)? 用简单测试：一行上隔子连跳
        Object s2 = g.createState();
        CnCheckers.State c2 = (CnCheckers.State) s2;
        for (int r = 0; r < 17; r++) Arrays.fill(c2.board[r], '.');
        // 中央行 r=8 长 9: c=0..8；格子 (8,2)、(8,3) 有子，(8,4) 空 → 从 (8,2) 跳?
        // 跳需要中间有子、远端为空：起点 (8,1) 邻 (8,2) 有子，对称 (8,3) 空 → 可以跳到 (8,3)。用 (8,2) 放黑子, (8,1) 红鼠, (8,3) 空
        c2.board[8][1] = 'r'; c2.board[8][2] = 'b'; c2.board[8][3] = '.';
        c2.turn = 'r';
        boolean hop = false;
        for (Map<String, Object> m : moves(g, s2)) {
            List<Object> pl = Json.asList(Json.asMap(m).get("path"));
            int[] to = Game.rc(pl.get(pl.size() - 1));
            if (to[0] == 8 && to[1] == 3 && pl.size() == 1) hop = true;
        }
        check("cncheckers 横向跳过邻子落到 (8,3)", hop);
        // AI 三档合法
        for (String lv : new String[]{"easy", "normal", "hard"}) {
            Object st0 = g.createState();
            long t0 = System.currentTimeMillis();
            Map<String, Object> mv = g.aiMove(st0, "r", lv);
            long dt = System.currentTimeMillis() - t0;
            boolean ok = false;
            try { g.applyMove(st0, mv); ok = true; } catch (Exception e) {}
            check("cncheckers AI(" + lv + ") 合法 " + mv + " 耗时 " + dt + "ms", ok && dt < 3000);
        }
        // 随机对局几步
        Random rnd = new Random(6);
        s = g.createState();
        int steps = 0;
        while (!g.isOver(s) && steps < 40) {
            ms = moves(g, s);
            if (ms.isEmpty()) break;
            s = g.applyMove(s, ms.get(rnd.nextInt(ms.size())));
            steps++;
        }
        check("cncheckers 随机 40 步无异常 (steps=" + steps + ")", steps >= 40 || g.isOver(s));
    }
}
