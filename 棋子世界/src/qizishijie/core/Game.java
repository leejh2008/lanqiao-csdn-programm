package qizishijie.core;

import java.util.List;
import java.util.Map;

/**
 * 棋种统一接口。state 为各棋种自己的状态对象，服务端只把它当不透明对象传递；
 * move 统一用 Map 表示（前端 JSON 直接对应）。
 */
public abstract class Game {
    public abstract String id();
    public abstract String name();
    /** 先手颜色：五子棋/国际象棋/围棋/跳棋为 b(黑) 或 w(白)，象棋为 r(红) */
    public abstract String firstColor();
    public abstract String secondColor();

    public abstract Object createState();
    public abstract Object copyState(Object s);

    public abstract String turn(Object s);
    public abstract boolean isOver(Object s);
    public abstract String winner(Object s);   // 无人获胜返回 null
    public abstract String reason(Object s);   // 结束原因，未结束返回 null

    /** 当前轮次一方的全部合法着法（给前端高亮与校验用）。 */
    public abstract List<Map<String, Object>> legalMoves(Object s);

    /** 校验并落子，返回新状态；非法抛 GameException。 */
    public abstract Object applyMove(Object s, Map<String, Object> move) throws GameException;

    /** AI 提示：返回建议着法（格式同 legalMoves 元素）。 */
    public abstract Map<String, Object> hint(Object s, String color);

    /** AI 对弈：level 取 easy / normal / hard。 */
    public abstract Map<String, Object> aiMove(Object s, String color, String level);

    /** 历史记录用的中文描述。 */
    public abstract String moveLabel(Object s, Map<String, Object> move);

    /** 强制结束（认输/超时/和棋）：返回带结束标记的新状态。 */
    public abstract Object forceEnd(Object s, String winner, String reason);

    /**
     * 落子后需要立刻提醒的消息（例如象棋长将警告）。
     * 每项含 color（被提醒方颜色）、title、text；没有则返回空列表。
     */
    public List<Map<String, Object>> stepAlerts(Object s) {
        return new java.util.ArrayList<Map<String, Object>>();
    }

    /**
     * 当前盘面的只读拷贝（行×列，null 表示空格，其余为棋子编码，首字符是所属颜色）。
     * 服务端用它对比落子前后盘面，记录被吃掉的棋子；无盘面的棋种返回 null。
     */
    public String[][] boardGrid(Object s) {
        return null;
    }

    /** 状态序列化为 JSON 字符串。 */
    public abstract String stateJson(Object s);

    public String colorLabel(String color) {
        if ("b".equals(color)) return "黑方";
        if ("w".equals(color)) return "白方";
        if ("r".equals(color)) return "红方";
        return color;
    }

    public String other(String color) {
        if ("b".equals(color)) return "w";
        if ("w".equals(color)) return "b";
        if ("r".equals(color)) return "b";
        if ("black".equals(color)) return "red";
        return color;
    }

    public static int[] rc(Object o) {
        List<Object> l = Json.asList(o);
        return new int[]{Json.num(l.size() > 0 ? l.get(0) : null, -1), Json.num(l.size() > 1 ? l.get(1) : null, -1)};
    }

    public static int num(Object m, String key) {
        return Json.num(Json.asMap(m).get(key), -1);
    }

    public static boolean isColor(String c) {
        return "b".equals(c) || "w".equals(c) || "r".equals(c);
    }
}
