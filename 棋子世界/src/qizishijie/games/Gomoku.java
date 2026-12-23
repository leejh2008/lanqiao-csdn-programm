package qizishijie.games;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.GameException;
import qizishijie.core.Json;

/** 五子棋：15×15，无禁手，五连即胜。 */
public class Gomoku extends Game {
    public static final int SIZE = 15;
    private static final int[][] DIRS = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
    private final Random rnd = new Random();

    public static class State {
        int[][] board = new int[SIZE][SIZE]; // 0 空 1 黑 2 白
        char turn = 'b';
        int count = 0;
        int lastX = -1, lastY = -1;
        char lastColor = 0;
        boolean over = false;
        char winner = 0;
        String reason = null;
    }

    @Override public String id() { return "gomoku"; }
    @Override public String name() { return "五子棋"; }
    @Override public String firstColor() { return "b"; }
    @Override public String secondColor() { return "w"; }

    @Override public Object createState() { return new State(); }

    @Override public Object copyState(Object o) {
        State s = (State) o;
        State n = new State();
        for (int y = 0; y < SIZE; y++) n.board[y] = s.board[y].clone();
        n.turn = s.turn; n.count = s.count; n.lastX = s.lastX; n.lastY = s.lastY;
        n.lastColor = s.lastColor; n.over = s.over; n.winner = s.winner; n.reason = s.reason;
        return n;
    }

    private static int stone(char c) { return c == 'b' ? 1 : (c == 'w' ? 2 : 0); }
    private static char colorOf(int v) { return v == 1 ? 'b' : (v == 2 ? 'w' : 0); }

    @Override public String turn(Object o) { return String.valueOf(((State) o).turn); }
    @Override public boolean isOver(Object o) { return ((State) o).over; }
    @Override public String winner(Object o) { State s = (State) o; return s.winner == 0 ? null : String.valueOf(s.winner); }
    @Override public String reason(Object o) { return ((State) o).reason; }

    private static boolean inBoard(int x, int y) { return x >= 0 && x < SIZE && y >= 0 && y < SIZE; }

    private static boolean checkFive(int[][] b, int x, int y, int c) {
        for (int d = 0; d < 4; d++) {
            int dx = DIRS[d][0], dy = DIRS[d][1];
            int n = 1;
            for (int k = 1; k < 5; k++) {
                int nx = x + dx * k, ny = y + dy * k;
                if (!inBoard(nx, ny) || b[ny][nx] != c) break;
                n++;
            }
            for (int k = 1; k < 5; k++) {
                int nx = x - dx * k, ny = y - dy * k;
                if (!inBoard(nx, ny) || b[ny][nx] != c) break;
                n++;
            }
            if (n >= 5) return true;
        }
        return false;
    }

    @Override public Object applyMove(Object o, Map<String, Object> mv) throws GameException {
        State s = (State) o;
        if (s.over) throw new GameException("对局已经结束");
        int x = num(mv, "x"), y = num(mv, "y");
        if (!inBoard(x, y)) throw new GameException("落点无效");
        if (s.board[y][x] != 0) throw new GameException("这里已经有棋子了");
        State n = (State) copyState(s);
        int c = stone(n.turn);
        n.board[y][x] = c;
        n.count++;
        n.lastX = x; n.lastY = y; n.lastColor = n.turn;
        if (checkFive(n.board, x, y, c)) {
            n.over = true; n.winner = n.turn; n.reason = "五连";
        } else if (n.count >= SIZE * SIZE) {
            n.over = true; n.winner = 0; n.reason = "棋盘已满，和棋";
        } else {
            n.turn = n.turn == 'b' ? 'w' : 'b';
        }
        return n;
    }

    @Override public List<Map<String, Object>> legalMoves(Object o) {
        State s = (State) o;
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        if (s.over) return list;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (s.board[y][x] == 0) list.add(point(x, y));
            }
        }
        return list;
    }

    private static Map<String, Object> point(int x, int y) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("x", x); m.put("y", y);
        return m;
    }

    private static List<int[]> candidates(int[][] board) {
        boolean any = false;
        boolean[][] mark = new boolean[SIZE][SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (board[y][x] == 0) continue;
                any = true;
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        int nx = x + dx, ny = y + dy;
                        if (inBoard(nx, ny) && board[ny][nx] == 0) mark[ny][nx] = true;
                    }
                }
            }
        }
        List<int[]> out = new ArrayList<int[]>();
        if (!any) { out.add(new int[]{7, 7}); return out; }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (mark[y][x]) out.add(new int[]{x, y});
            }
        }
        return out;
    }

    private static int lineScore(int[][] b, int x, int y, int color, int dx, int dy) {
        int f = 0, back = 0, of = 0, ob = 0;
        int nx = x + dx, ny = y + dy;
        while (inBoard(nx, ny) && b[ny][nx] == color) { f++; nx += dx; ny += dy; }
        if (inBoard(nx, ny) && b[ny][nx] == 0) of = 1;
        nx = x - dx; ny = y - dy;
        while (inBoard(nx, ny) && b[ny][nx] == color) { back++; nx -= dx; ny -= dy; }
        if (inBoard(nx, ny) && b[ny][nx] == 0) ob = 1;
        int total = 1 + f + back;
        int opens = of + ob;
        if (total >= 5) return 10000000;
        if (total == 4) return opens == 2 ? 1000000 : (opens == 1 ? 100000 : 0);
        if (total == 3) return opens == 2 ? 80000 : (opens == 1 ? 8000 : 0);
        if (total == 2) return opens == 2 ? 3000 : (opens == 1 ? 400 : 0);
        return opens == 2 ? 60 : 10;
    }

    private static int pointScore(int[][] b, int x, int y, int color) {
        if (b[y][x] != 0) return -1;
        int sum = 0;
        for (int d = 0; d < 4; d++) sum += lineScore(b, x, y, color, DIRS[d][0], DIRS[d][1]);
        return sum;
    }

    private static class Cand {
        int x, y, self, def;
        double score;
    }

    private static List<Cand> scored(int[][] board, int color) {
        int opp = color == 1 ? 2 : 1;
        List<Cand> list = new ArrayList<Cand>();
        for (int[] p : candidates(board)) {
            Cand c = new Cand();
            c.x = p[0]; c.y = p[1];
            c.self = pointScore(board, p[0], p[1], color);
            c.def = pointScore(board, p[0], p[1], opp);
            double center = 20 - Math.abs(p[0] - 7) - Math.abs(p[1] - 7);
            c.score = c.self * 1.05 + c.def * 0.95 + center;
            list.add(c);
        }
        list.sort((a, b) -> Double.compare(b.score, a.score));
        return list;
    }

    @Override public Map<String, Object> aiMove(Object o, String color, String level) {
        State s = (State) o;
        if (s.over) return null;
        List<Cand> list = scored(s.board, stone(color.charAt(0)));
        if (list.isEmpty()) return null;
        if ("easy".equals(level)) {
            int n = Math.min(5, list.size());
            Cand c = list.get(rnd.nextInt(n));
            return point(c.x, c.y);
        }
        return point(list.get(0).x, list.get(0).y);
    }

    @Override public Map<String, Object> hint(Object o, String color) {
        return aiMove(o, color, "hard");
    }

    @Override public String moveLabel(Object o, Map<String, Object> mv) {
        int x = num(mv, "x"), y = num(mv, "y");
        if (x < 0) return "";
        return (char) ('A' + x) + String.valueOf(SIZE - y);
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
        for (int y = 0; y < SIZE; y++) {
            if (y > 0) sb.append(',');
            sb.append('[');
            for (int x = 0; x < SIZE; x++) { if (x > 0) sb.append(','); sb.append(s.board[y][x]); }
            sb.append(']');
        }
        sb.append("],\"turn\":\"").append(s.turn).append('"');
        sb.append(",\"count\":").append(s.count);
        sb.append(",\"lastMove\":");
        if (s.lastX < 0) sb.append("null");
        else sb.append("{\"x\":").append(s.lastX).append(",\"y\":").append(s.lastY).append(",\"color\":\"").append(s.lastColor).append("\"}");
        sb.append(",\"over\":").append(s.over);
        sb.append(",\"winner\":").append(s.winner == 0 ? "null" : "\"" + s.winner + "\"");
        sb.append(",\"reason\":").append(s.reason == null ? "null" : "\"" + s.reason + "\"");
        sb.append('}');
        return sb.toString();
    }
}
