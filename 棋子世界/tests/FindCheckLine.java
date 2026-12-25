import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import qizishijie.core.Game;
import qizishijie.core.Games;
import qizishijie.core.Json;

/** 临时工具：随机对弈找一条能走出“将军”的着法序列，供浏览器端到端测试使用。 */
public class FindCheckLine {
    public static void main(String[] args) throws Exception {
        Game g = Games.byId("xiangqi");
        Random rnd = new Random(20261225L);
        for (int attempt = 0; attempt < 200; attempt++) {
            Object s = g.createState();
            List<Map<String, Object>> path = new ArrayList<Map<String, Object>>();
            for (int i = 0; i < 40; i++) {
                String js = g.stateJson(s);
                if (js.contains("\"check\":\"b\"") || js.contains("\"check\":\"r\"")) {
                    System.out.println("FOUND attempt=" + attempt + " step=" + i + " check=" + (js.contains("\"check\":\"b\"") ? "b" : "r"));
                    for (Map<String, Object> m : path) System.out.println(Json.stringify(m));
                    return;
                }
                if (g.isOver(s)) break;
                List<Map<String, Object>> ms = g.legalMoves(s);
                if (ms.isEmpty()) break;
                // 优先找能直接将军的着法（双方任意配合）
                Map<String, Object> pick = null;
                for (Map<String, Object> m : ms) {
                    Object ns = g.applyMove(s, m);
                    String njs = g.stateJson(ns);
                    if (njs.contains("\"check\":\"b\"") || njs.contains("\"check\":\"r\"")) { pick = m; break; }
                }
                if (pick == null) pick = ms.get(rnd.nextInt(ms.size()));
                path.add(pick);
                s = g.applyMove(s, pick);
            }
        }
        System.out.println("not found");
    }
}
