import java.util.*;
import qizishijie.core.*;
import qizishijie.games.*;

public class TestMoreGames {
    static int pass = 0, fail = 0;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (ok) pass++; else fail++; }

    static Map<String, Object> mv(Object... kv) {
        Map<String, Object> m = new HashMap<String, Object>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }
    static Map<String, Object> rcMove(int fr, int fc, int tr, int tc) {
        Map<String, Object> m = new HashMap<String, Object>();
        m.put("from", Arrays.asList(fr, fc));
        m.put("to", Arrays.asList(tr, tc));
        return m;
    }

    public static void main(String[] a) throws Exception {
        testTicTacToe();
        testDots();
        testMancala();
        testNineMens();
        testJunqi();
        testFeixingqi();
        System.out.println("PASS=" + pass + " FAIL=" + fail);
        if (fail > 0) System.exit(1);
    }

    // ================= 井字棋 =================
    static void testTicTacToe() throws Exception {
        Game g = new TicTacToe();
        Object s = g.createState();
        int[][] seq = {{0, 0}, {1, 0}, {0, 1}, {1, 1}, {0, 2}};
        for (int[] p : seq) s = g.applyMove(s, mv("x", p[0], "y", p[1]));
        check("tictactoe 红方横三连获胜", g.isOver(s) && "r".equals(g.winner(s)) && "三子连珠".equals(g.reason(s)));
        // 重复落子被拒
        Object s0 = g.createState();
        s0 = g.applyMove(s0, mv("x", 1, "y", 1));
        boolean dup = false;
        try { g.applyMove(s0, mv("x", 1, "y", 1)); } catch (GameException e) { dup = true; }
        check("tictactoe 重复落子被拒绝", dup);
        // 和棋：填满无三连
        int[][] draw = {{0, 0}, {0, 1}, {0, 2}, {1, 1}, {1, 0}, {1, 2}, {2, 1}, {2, 0}, {2, 2}};
        s = g.createState();
        for (int[] p : draw) s = g.applyMove(s, mv("x", p[0], "y", p[1]));
        check("tictactoe 下满无三连判和", g.isOver(s) && g.winner(s) == null);
        for (String lv : new String[]{"easy", "normal", "hard"}) {
            s = g.createState();
            Map<String, Object> m = g.aiMove(s, "r", lv);
            boolean ok = false;
            try { g.applyMove(s, m); ok = true; } catch (Exception e) {}
            check("tictactoe AI(" + lv + ") 合法 " + m, ok);
        }
        // hard 必堵：红占 (0,0)(0,1)，黑应下 (0,2)
        s = g.createState();
        s = g.applyMove(s, mv("x", 0, "y", 0)); s = g.applyMove(s, mv("x", 0, "y", 1));
        s = g.applyMove(s, mv("x", 1, "y", 0)); s = g.applyMove(s, mv("x", 1, "y", 1));
        Map<String, Object> m = g.aiMove(s, "r", "hard");
        check("tictactoe hard 必堵对方三连 " + m, Integer.valueOf(2).equals(m.get("x")) && Integer.valueOf(0).equals(m.get("y")));
    }

    // ================= 点格棋 =================
    static void testDots() throws Exception {
        Game g = new DotsAndBoxes();
        Object s = g.createState();
        // 红画 e0(上), 黑 e1, 红 e4(下), 黑 e5, 红 e20(左), 黑 e6, 红 e21(右) → 红占 (0,0) 并继续
        int[] es = {0, 1, 4, 5, 20, 21};
        for (int e : es) s = g.applyMove(s, mv("edge", e));
        s = g.applyMove(s, mv("edge", 22)); // 红继续画另一条边（不完成方格也行）
        DotsAndBoxes.State st = (DotsAndBoxes.State) s;
        // 此时应仍为红方回合（上一手若未得格则换手；上面用 e22 探路，改测得分）
        Object s2 = g.createState();
        int[] es2 = {0, 1, 4, 5, 20, 21};
        for (int e : es2) s2 = g.applyMove(s2, mv("edge", e));
        // 其实需要在第 7 手补右边 e21，序列已含 e21 于黑方回合？调整：
        s2 = g.createState();
        s2 = g.applyMove(s2, mv("edge", 0));  // r 上
        s2 = g.applyMove(s2, mv("edge", 1));  // b
        s2 = g.applyMove(s2, mv("edge", 4));  // r 下
        s2 = g.applyMove(s2, mv("edge", 5));  // b
        s2 = g.applyMove(s2, mv("edge", 20)); // r 左
        s2 = g.applyMove(s2, mv("edge", 6));  // b（此时左上有3边？不管）
        s2 = g.applyMove(s2, mv("edge", 21)); // r 右 → 完成 (0,0)
        DotsAndBoxes.State d = (DotsAndBoxes.State) s2;
        check("dots 围成方格的红方得分并继续", "r".equals(String.valueOf(g.turn(s2))) && d.scoreR == 1 && d.box[0][0] == 'r');
        boolean dup = false;
        try { g.applyMove(s2, mv("edge", 0)); } catch (GameException e) { dup = true; }
        check("dots 重复画边被拒绝", dup);
        // 随机整局
        Random rnd = new Random(3);
        for (String lv : new String[]{"easy", "normal", "hard"}) {
            Object st2 = g.createState();
            boolean ok = true; int steps = 0;
            while (!g.isOver(st2) && steps < 60) {
                Map<String, Object> m = rnd.nextBoolean() ? g.aiMove(st2, g.turn(st2), lv) : randomDotsMove(g, st2, rnd);
                try { st2 = g.applyMove(st2, m); } catch (Exception e) { ok = false; System.out.println("  dots err " + e + " move=" + m); break; }
                steps++;
            }
            check("dots 随机+AI(" + lv + ") 能下完 (" + steps + " 手, " + g.reason(st2) + ")", ok && g.isOver(st2));
        }
    }
    static Map<String, Object> randomDotsMove(Game g, Object s, Random rnd) {
        List<Integer> free = new ArrayList<Integer>();
        String json = g.stateJson(s);
        for (int e = 0; e < 40; e++) free.add(e);
        Collections.shuffle(free, rnd);
        for (int e : free) {
            try { g.applyMove(s, mv("edge", e)); return mv("edge", e); } catch (Exception ex) {}
        }
        return mv("edge", 0);
    }

    // ================= 播棋 =================
    static void testMancala() throws Exception {
        Game g = new Mancala();
        Mancala.State s = (Mancala.State) g.createState();
        int sum = s.storeR + s.storeB;
        for (int r = 0; r < 2; r++) for (int c = 0; c < 6; c++) sum += s.pits[r][c];
        check("mancala 初始 48 颗石子 每坑 4", sum == 48 && s.pits[1][0] == 4 && s.pits[0][5] == 4);
        // 红选第 3 坑（col2）：4 颗依次落 col3,4,5 与红仓 → 红仓 +1 且连走
        Mancala.State n = (Mancala.State) g.applyMove(s, mv("x", 2, "y", 1));
        check("mancala 落进己仓可连走", n.storeR == 1 && n.turn == 'r' && n.pits[1][2] == 0 && n.pits[1][5] == 5);
        // 收子：构造局面 红 col4=1，红 col5=0，对面黑 col5=3；红走 col4 落在空 col5 → 收 1+3=4
        Mancala.State c = (Mancala.State) g.createState();
        for (int cc = 0; cc < 6; cc++) { c.pits[0][cc] = 0; c.pits[1][cc] = 0; }
        c.pits[1][4] = 1; c.pits[0][5] = 3; c.pits[1][0] = 2; c.pits[0][0] = 2;
        c.turn = 'r'; c.over = false; c.storeR = 0; c.storeB = 0;
        Mancala.State r = (Mancala.State) g.applyMove(c, mv("x", 4, "y", 1));
        check("mancala 落空坑收对面一坑", r.storeR == 4 && r.pits[1][5] == 0 && r.pits[0][5] == 0 && r.capture && r.turn == 'b');
        // 终局清盘：黑行全空，红方走一手后结算
        Mancala.State e = (Mancala.State) g.createState();
        for (int cc = 0; cc < 6; cc++) { e.pits[0][cc] = 0; e.pits[1][cc] = 0; }
        e.pits[1][0] = 1; e.pits[1][1] = 5; e.turn = 'r'; e.storeR = 3; e.storeB = 2; e.over = false;
        Mancala.State r2 = (Mancala.State) g.applyMove(e, mv("x", 0, "y", 1));
        check("mancala 一方清空立即结算并计入剩余石子", r2.over && r2.winner == 'r' && r2.storeR >= 9 && r2.pits[1][1] == 0);
        for (String lv : new String[]{"easy", "normal", "hard"}) {
            Object st = g.createState();
            Map<String, Object> m = g.aiMove(st, "r", lv);
            boolean ok = false;
            try { g.applyMove(st, m); ok = true; } catch (Exception ex) {}
            check("mancala AI(" + lv + ") 合法 " + m, ok);
        }
        // AI 自对弈至结束
        Object st = g.createState();
        int steps = 0; boolean ok = true;
        while (!g.isOver(st) && steps < 200) {
            Map<String, Object> m = g.aiMove(st, g.turn(st), steps % 7 == 0 ? "normal" : "easy");
            try { st = g.applyMove(st, m); } catch (Exception ex) { ok = false; System.out.println("  mancala err " + ex); break; }
            steps++;
        }
        check("mancala AI 自对弈能结束 (" + steps + " 步, " + g.reason(st) + ")", ok && g.isOver(st));
    }

    // ================= 九子棋 =================
    static void testNineMens() throws Exception {
        Game g = new NineMens();
        Object s = g.createState();
        check("ninemens 初始 24 个空位可摆子", g.legalMoves(s).size() == 24);
        // 红占 (0,0),(3,0),(6,0) 即索引 0,1,2 → 成磨坊吃子
        s = g.applyMove(s, mv("x", 0, "y", 0)); // r idx0
        s = g.applyMove(s, mv("x", 1, "y", 1)); // b idx8
        s = g.applyMove(s, mv("x", 3, "y", 0)); // r idx1
        s = g.applyMove(s, mv("x", 3, "y", 1)); // b idx9
        s = g.applyMove(s, mv("x", 6, "y", 0)); // r idx2 → 磨坊
        check("ninemens 成磨坊后须先吃子", g.legalMoves(s).size() == 2 && g.legalMoves(s).get(0).containsKey("x") && !g.legalMoves(s).get(0).containsKey("from"));
        NineMens.State st = (NineMens.State) s;
        check("ninemens 磨坊待吃状态正确", st.remove == 'r' && st.turn == 'r');
        // 吃掉黑方索引 8 的棋子 (y=1,x=1)
        int before = 0; for (int i = 0; i < 24; i++) if (st.board[i] == 'b') before++;
        s = g.applyMove(s, mv("x", 1, "y", 1));
        NineMens.State st2 = (NineMens.State) s;
        int after = 0; for (int i = 0; i < 24; i++) if (st2.board[i] == 'b') after++;
        check("ninemens 吃子后换手", before == 2 && after == 1 && st2.remove == 0 && st2.turn == 'b' && st2.lastRemoved == 8);
        // 摆子阶段不能走子：黑方继续摆
        Map<String, Object> lastB = g.legalMoves(s).get(0);
        check("ninemens 摆子阶段只允许摆子", !lastB.containsKey("from"));
        // 走成磨坊后才能吃、不能走子阶段乱吃：直接构造移动阶段
        NineMens.State m = (NineMens.State) g.createState();
        m.placedR = 9; m.placedB = 9;
        for (int i = 0; i < 24; i++) m.board[i] = 0;
        m.board[0] = 'r'; m.board[1] = 'r'; m.board[8] = 'r'; m.board[9] = 'r'; // 红 4 子
        m.board[10] = 'b'; m.board[11] = 'b'; m.board[12] = 'b'; m.board[14] = 'b'; m.board[15] = 'b'; // 黑 5 子
        m.turn = 'r';
        // 红 (0,0) idx0 走到 (0,3) idx7（相邻且不成磨坊）
        Object t = g.applyMove(m, rcMove(0, 0, 0, 3));
        NineMens.State t2 = (NineMens.State) t;
        check("ninemens 摆完后可沿连线走子", t2.board[0] == 0 && t2.board[7] == 'r' && t2.turn == 'b');
        // 飞子：红剩 3 子时可飞到任意空位
        NineMens.State f = (NineMens.State) g.createState();
        f.placedR = 9; f.placedB = 9;
        for (int i = 0; i < 24; i++) f.board[i] = 0;
        f.board[0] = 'r'; f.board[1] = 'r'; f.board[8] = 'r';
        f.board[10] = 'b'; f.board[11] = 'b'; f.board[12] = 'b'; f.board[13] = 'b';
        f.turn = 'r';
        boolean flyOk = false;
        for (Map<String, Object> m2 : g.legalMoves(f)) {
            if (m2.containsKey("to")) {
                int[] to = (int[]) m2.get("to");
                int idx = NineMens.pointIndex(to[0], to[1]);
                if (idx == 22) flyOk = true; // 远处空位
            }
        }
        check("ninemens 三子可飞任意空位", flyOk);
        // 无子可动判负 / 不足三子判负
        NineMens.State lose = (NineMens.State) g.createState();
        lose.placedR = 9; lose.placedB = 9;
        for (int i = 0; i < 24; i++) lose.board[i] = 0;
        // 黑 2 子 + 红 9 子 → 黑已不足 3，只要轮到黑即负（通过红吃子触发）
        lose.board[0] = 'r'; lose.board[1] = 'r'; lose.board[2] = 'r'; lose.board[3] = 'r'; lose.board[4] = 'r';
        lose.board[5] = 'b'; lose.board[6] = 'b';
        lose.turn = 'r'; lose.remove = 'r';
        Object fin = g.applyMove(lose, mv("x", NineMens.PTS[5][1], "y", NineMens.PTS[5][0]));
        check("ninemens 对方不足三子判负", g.isOver(fin) && "r".equals(g.winner(fin)));
        // 三档 AI
        for (String lv : new String[]{"easy", "normal", "hard"}) {
            Object stt = g.createState();
            Map<String, Object> m3 = g.aiMove(stt, "r", lv);
            boolean ok = false;
            try { g.applyMove(stt, m3); ok = true; } catch (Exception ex) {}
            check("ninemens AI(" + lv + ") 初始合法 " + m3, ok);
        }
        // 随机对局（随机合法着法）
        Random rnd = new Random(5);
        Object cur = g.createState();
        int steps = 0; boolean ok = true;
        while (!g.isOver(cur) && steps < 300) {
            List<Map<String, Object>> lm = g.legalMoves(cur);
            if (lm.isEmpty()) { ok = false; break; }
            Map<String, Object> pick = steps % 23 == 0 ? g.aiMove(cur, g.turn(cur), steps % 46 == 0 ? "normal" : "easy") : lm.get(rnd.nextInt(lm.size()));
            try { cur = g.applyMove(cur, pick); } catch (Exception ex) { ok = false; System.out.println("  ninemens err " + ex + " pick=" + pick); break; }
            steps++;
        }
        check("ninemens 随机对局推进正常 (" + steps + " 步, over=" + g.isOver(cur) + ")", ok);
    }

    // ================= 军棋 =================
    static void testJunqi() throws Exception {
        Game g = new Junqi();
        Junqi.State s = (Junqi.State) g.createState();
        int r = 0, b = 0, camps = 0, hqR = 0;
        for (int y = 0; y < 12; y++) for (int c = 0; c < 5; c++) {
            String p = s.board[y][c];
            if (p != null) { if (p.charAt(0) == 'r') r++; else b++; }
            if (Junqi.isCamp(y, c)) { camps++; if (p != null) camps += 100; }
        }
        check("junqi 双方各 25 子、5 个行营留空", r == 25 && b == 25 && camps == 10);
        check("junqi 军旗位于大本营", "rQ".equals(s.board[11][1]) && "bQ".equals(s.board[0][1]));
        List<Map<String, Object>> lm = g.legalMoves(s);
        check("junqi 红方有合法着法 (" + lm.size() + ")", lm.size() > 20);
        // 工兵拐弯：构造空盘 rG(5,2) 与 rN(4,0)
        Junqi.State c = (Junqi.State) g.createState();
        for (int y = 0; y < 12; y++) for (int x = 0; x < 5; x++) c.board[y][x] = null;
        c.board[5][2] = "rG"; c.board[4][0] = "rN"; c.turn = 'r';
        List<Map<String, Object>> cg = g.legalMoves(c);
        boolean gTurn = false, nTurn = false;
        for (Map<String, Object> m : cg) {
            int[] fr = (int[]) m.get("from"), to = (int[]) m.get("to");
            int frr = fr[0], fcc = fr[1], tr = to[0], tc = to[1];
            if (frr == 5 && fcc == 2 && tr == 6 && tc == 4) gTurn = true;
            if (frr == 4 && fcc == 0 && tr == 5 && tc == 4) nTurn = true;
        }
        check("junqi 工兵铁路上可拐弯到 (6,4)", gTurn);
        check("junqi 普通棋子铁路只能走直线", !nTurn);
        // 战斗：司令吃军长、排长碰师长阵亡、同级同归于尽、炸弹同归于尽、工兵挖雷、碰雷同归于尽
        Junqi.State f;
        f = emptyJunqi(); f.board[5][0] = "rS"; f.board[4][0] = "bJ"; f.turn = 'r';
        f.board[0][1] = "bQ"; f.board[0][3] = "bD"; f.board[11][1] = "rQ"; f.board[11][3] = "rD";
        f = (Junqi.State) g.applyMove(f, rcMove(5, 0, 4, 0));
        check("junqi 司令吃军长并占据其位", "rS".equals(f.board[4][0]) && f.board[5][0] == null && f.turn == 'b');
        f = emptyJunqi(); f.board[5][0] = "rS"; f.board[4][0] = "bJ"; f.turn = 'r';
        f.board[5][2] = "rP"; f.board[4][2] = "bZ";
        f = (Junqi.State) g.applyMove(f, rcMove(5, 2, 4, 2));
        check("junqi 排长碰师长阵亡", f.board[4][2] != null && "bZ".equals(f.board[4][2]) && f.board[5][2] == null);
        f = emptyJunqi(); f.board[5][0] = "rS"; f.board[4][0] = "bZ"; f.turn = 'r';
        f.board[5][2] = "rZ"; f.board[4][2] = "bZ";
        f = (Junqi.State) g.applyMove(f, rcMove(5, 2, 4, 2));
        check("junqi 同级同归于尽", f.board[4][2] == null && f.board[5][2] == null);
        f = emptyJunqi(); f.board[5][0] = "rB"; f.board[4][0] = "bS"; f.turn = 'r';
        f.board[0][1] = "bQ"; f.board[11][1] = "rQ";
        f = (Junqi.State) g.applyMove(f, rcMove(5, 0, 4, 0));
        check("junqi 炸弹与司令同归于尽", f.board[4][0] == null && f.board[5][0] == null);
        f = emptyJunqi(); f.board[5][0] = "rG"; f.board[4][0] = "bD"; f.turn = 'r';
        f = (Junqi.State) g.applyMove(f, rcMove(5, 0, 4, 0));
        check("junqi 工兵挖地雷存活", "rG".equals(f.board[4][0]));
        f = emptyJunqi(); f.board[5][0] = "rS"; f.board[4][0] = "bD"; f.turn = 'r';
        f = (Junqi.State) g.applyMove(f, rcMove(5, 0, 4, 0));
        check("junqi 非工兵碰雷同归于尽", f.board[4][0] == null && f.board[5][0] == null);
        // 行营保护
        f = emptyJunqi(); f.board[1][1] = "rS"; f.board[2][1] = "bN"; f.turn = 'r';
        boolean atkCamp = false;
        for (Map<String, Object> m : g.legalMoves(f)) {
            int[] to = (int[]) m.get("to");
            if (to[0] == 2 && to[1] == 1) atkCamp = true;
        }
        check("junqi 行营中的棋子不可被攻击", !atkCamp);
        // 夺旗获胜
        f = emptyJunqi(); f.board[1][1] = "rS"; f.board[0][1] = "bQ"; f.board[0][3] = "bD"; f.turn = 'r';
        f = (Junqi.State) g.applyMove(f, rcMove(1, 1, 0, 1));
        check("junqi 夺得军旗立即获胜", g.isOver(f) && "r".equals(g.winner(f)));
        // 进大本营后不可再动
        f = emptyJunqi(); f.board[10][3] = "rS"; f.turn = 'r'; f.board[11][1] = "rQ";
        f.board[4][0] = "bP"; f.board[0][1] = "bQ";
        f = (Junqi.State) g.applyMove(f, rcMove(10, 3, 11, 3));
        f.turn = 'r';
        boolean canMoveFromHq = false;
        for (Map<String, Object> m : g.legalMoves(f)) {
            int[] fr = (int[]) m.get("from");
            if (fr[0] == 11 && fr[1] == 3) canMoveFromHq = true;
        }
        check("junqi 进入大本营后不可移动", !canMoveFromHq);
        // AI 三档
        for (String lv : new String[]{"easy", "normal", "hard"}) {
            Junqi.State st = (Junqi.State) g.createState();
            long t0 = System.currentTimeMillis();
            Map<String, Object> m = g.aiMove(st, "r", lv);
            boolean ok = false;
            try { g.applyMove(st, m); ok = true; } catch (Exception ex) {}
            check("junqi AI(" + lv + ") 合法 " + m + " (" + (System.currentTimeMillis() - t0) + "ms)", ok);
        }
        // 随机对局：AI easy 互下 60 手不报错
        Object cur = g.createState();
        boolean ok = true; int steps = 0;
        long t0 = System.currentTimeMillis();
        while (!g.isOver(cur) && steps < 60) {
            Map<String, Object> m = g.aiMove(cur, g.turn(cur), steps < 2 ? "normal" : "easy");
            try { cur = g.applyMove(cur, m); } catch (Exception ex) { ok = false; System.out.println("  junqi err " + ex); break; }
            steps++;
        }
        check("junqi AI 对局 60 手无异常 (" + steps + " 手, " + (System.currentTimeMillis() - t0) + "ms)", ok && steps >= 10);
        // 悔棋链：copyState 独立性
        Junqi.State st0 = (Junqi.State) g.createState();
        Object st1 = g.applyMove(st0, g.legalMoves(st0).get(0));
        check("junqi copyState 不污染旧状态", st0.board[6][0] != null || st0.board[6][1] != null);
    }
    static Junqi.State emptyJunqi() throws Exception {
        Junqi.State f = (Junqi.State) new Junqi().createState();
        for (int y = 0; y < 12; y++) for (int x = 0; x < 5; x++) f.board[y][x] = null;
        return f;
    }

    // ================= 飞行棋 =================
    static void testFeixingqi() throws Exception {
        Game g = new Feixingqi();
        Feixingqi.State s = (Feixingqi.State) g.createState();
        List<Map<String, Object>> lm = g.legalMoves(s);
        check("feixingqi 开局只能掷骰子", lm.size() == 1 && lm.get(0).containsKey("roll"));
        // 掷骰子流程：循环到出现 6，然后起飞
        Object cur = g.createState();
        boolean sawSix = false, sawLaunch = false, ok = true;
        Random rnd = new Random(1);
        for (int i = 0; i < 60 && !(sawSix && sawLaunch); i++) {
            String t = g.turn(cur);
            int dice = ((Feixingqi.State) cur).dice;
            Map<String, Object> m;
            if (dice == 0) m = mv("roll", 1);
            else {
                List<Map<String, Object>> list = g.legalMoves(cur);
                if (list.isEmpty()) { ok = false; break; }
                m = list.get(rnd.nextInt(list.size()));
                if (dice == 6) sawSix = true;
            }
            try { cur = g.applyMove(cur, m); } catch (Exception ex) { ok = false; System.out.println("  fxq err " + ex + " m=" + m); break; }
            if (dice == 6 && !((Feixingqi.State) cur).lastRollOnly) sawLaunch = true;
        }
        check("feixingqi 掷出 6 可起飞并再掷一次", ok && sawSix && sawLaunch);
        // 到达终点获胜
        Feixingqi.State f = (Feixingqi.State) g.createState();
        f.pos[0][0] = 56; f.pos[0][1] = 56; f.pos[0][2] = 56; f.pos[0][3] = 50;
        f.dice = 6; f.turn = 'r';
        Object fin = g.applyMove(f, mv("piece", 3));
        check("feixingqi 四机到终点获胜", g.isOver(fin) && "r".equals(g.winner(fin)));
        // 超出终点不能走
        Feixingqi.State o = (Feixingqi.State) g.createState();
        o.pos[0][0] = 54; o.dice = 4; o.turn = 'r';
        boolean rejected = false;
        try { g.applyMove(o, mv("piece", 0)); } catch (GameException e) { rejected = true; }
        check("feixingqi 超出终点拒绝", rejected);
        // 击落：红机 9 走 1 到 10，黑机在航线绝对格 10（黑相对 36）
        Feixingqi.State k = (Feixingqi.State) g.createState();
        k.pos[0][0] = 9; k.pos[1][0] = 36; k.dice = 1; k.turn = 'r';
        Object kk = g.applyMove(k, mv("piece", 0));
        Feixingqi.State k2 = (Feixingqi.State) kk;
        check("feixingqi 落在对方飞机格将其击落回机场", k2.pos[0][0] == 10 && k2.pos[1][0] == -1 && k2.turn == 'b');
        // 掷 6 后走完仍是本方回合
        Feixingqi.State x = (Feixingqi.State) g.createState();
        x.pos[0][0] = 5; x.dice = 6; x.turn = 'r';
        Feixingqi.State x2 = (Feixingqi.State) g.applyMove(x, mv("piece", 0));
        check("feixingqi 掷 6 走完可再掷", x2.pos[0][0] == 11 && x2.turn == 'r' && x2.dice == 0);
        // AI 三档
        for (String lv : new String[]{"easy", "normal", "hard"}) {
            Feixingqi.State a = (Feixingqi.State) g.createState();
            Map<String, Object> m = g.aiMove(a, "r", lv);
            boolean ok2 = false;
            try { g.applyMove(a, m); ok2 = true; } catch (Exception ex) {}
            check("feixingqi AI(" + lv + ") 掷骰合法 " + m, ok2);
            // 给个骰子点数再让 AI 选子
            Feixingqi.State a2 = (Feixingqi.State) g.createState();
            a2.turn = 'r'; a2.dice = 5; a2.pos[0] = new int[]{3, 12, 30, -1};
            Map<String, Object> m2 = g.aiMove(a2, "r", lv);
            boolean ok3 = false;
            try { g.applyMove(a2, m2); ok3 = true; } catch (Exception ex) {}
            check("feixingqi AI(" + lv + ") 选子合法 " + m2, ok3);
        }
        // AI 自对弈
        Object st = g.createState();
        int steps = 0; boolean ok4 = true;
        while (!g.isOver(st) && steps < 800) {
            Map<String, Object> m = g.aiMove(st, g.turn(st), "normal");
            if (m == null) { ok4 = false; break; }
            try { st = g.applyMove(st, m); } catch (Exception ex) { ok4 = false; System.out.println("  fxq ai err " + ex + " m=" + m); break; }
            steps++;
        }
        check("feixingqi AI 自对弈可结束 (" + steps + " 手, " + g.reason(st) + ")", ok4 && g.isOver(st));
    }
}
