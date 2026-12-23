package qizishijie.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 计时器：服务端权威记录剩余时间与回合开始时间，前端按 serverNow 插值显示。
 * inc：总时 + 每步加秒；byo：总时 + N 次读秒（每次 30 秒）。
 * moveLimitMs：单步思考上限（默认 90 秒，主时阶段生效；读秒阶段以每步读秒时间为准）。
 */
public class Clock {
    public String kind; // "inc" | "byo"
    public Map<String, Long> remaining = new LinkedHashMap<String, Long>();
    public Map<String, Integer> periods = new LinkedHashMap<String, Integer>();
    public long inc = 0;
    public long periodMs = 0;
    public long moveLimitMs = 90 * 1000L;
    public long turnStart;

    public static Clock create(String gameId) {
        return create(gameId, 0);
    }

    /** mainMs：发起人选择的总时长（毫秒）；<=0 时用默认（围棋 15 分钟，其余 10 分钟）。 */
    public static Clock create(String gameId, long mainMs) {
        Clock c = new Clock();
        c.turnStart = System.currentTimeMillis();
        c.moveLimitMs = 90 * 1000L;
        if ("go".equals(gameId)) {
            c.kind = "byo";
            long main = mainMs > 0 ? mainMs : 15 * 60 * 1000L;
            c.remaining.put("b", main);
            c.remaining.put("w", main);
            c.periods.put("b", 3);
            c.periods.put("w", 3);
            c.periodMs = 30 * 1000L;
        } else {
            c.kind = "inc";
            long main = mainMs > 0 ? mainMs : 10 * 60 * 1000L;
            c.remaining.put("b", main);
            c.remaining.put("w", main);
            c.remaining.put("r", main);
            c.inc = 5 * 1000L;
        }
        return c;
    }

    public long rem(String color) {
        Long v = remaining.get(color);
        return v == null ? 0 : v;
    }

    public void setRem(String color, long v) { remaining.put(color, v); }

    public int per(String color) {
        Integer v = periods.get(color);
        return v == null ? 0 : v;
    }

    public void setPer(String color, int v) { periods.put(color, v); }

    /** 落子后结算：扣掉本方本步用时；加秒制补加 inc；读秒制主时用完则保持 0。 */
    public void applyMove(String mover, long now) {
        long elapsed = Math.max(0, now - turnStart);
        if ("byo".equals(kind)) {
            if (rem(mover) > 0) setRem(mover, Math.max(0, rem(mover) - elapsed));
        } else {
            setRem(mover, Math.max(0, rem(mover) - elapsed) + inc);
        }
        turnStart = now;
    }

    public String toJson(long now) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"kind\":\"").append(kind).append("\",\"remaining\":{");
        boolean first = true;
        for (Map.Entry<String, Long> e : remaining.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(e.getKey()).append("\":").append(e.getValue());
        }
        sb.append("},\"periods\":{");
        first = true;
        for (Map.Entry<String, Integer> e : periods.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(e.getKey()).append("\":").append(e.getValue());
        }
        sb.append("},\"inc\":").append(inc);
        sb.append(",\"periodMs\":").append(periodMs);
        sb.append(",\"moveLimitMs\":").append(moveLimitMs);
        sb.append(",\"turnStart\":").append(turnStart);
        sb.append(",\"serverNow\":").append(now);
        sb.append('}');
        return sb.toString();
    }
}
