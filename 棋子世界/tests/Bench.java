import java.util.List;
import java.util.Map;

import qizishijie.core.Game;
import qizishijie.core.Games;

/** AI 三档耗时测试：java -cp classes Bench */
public class Bench {
    public static void main(String[] args) throws Exception {
        for (Game g : Games.all()) {
            Object s = g.createState();
            // 走几步进入中局
            for (int i = 0; i < 4 && !g.isOver(s); i++) {
                List<Map<String, Object>> ms = g.legalMoves(s);
                if (ms.isEmpty()) break;
                s = g.applyMove(s, ms.get(ms.size() / 2));
            }
            for (String level : new String[]{"easy", "normal", "hard", "hint"}) {
                long t0 = System.currentTimeMillis();
                Map<String, Object> mv = g.aiMove(s, g.turn(s), level);
                long ms = System.currentTimeMillis() - t0;
                System.out.println(g.id() + " " + level + " ms=" + ms + " ok=" + (mv != null));
            }
        }
    }
}
