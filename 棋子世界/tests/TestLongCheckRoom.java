import java.util.LinkedHashMap;
import java.util.Map;

import qizishijie.games.Xiangqi;
import qizishijie.server.Room;
import qizishijie.server.RoomManager;

/** 临时联调：通过 RoomManager 走完整长将流程，检查警告 notice 与判负。 */
public class TestLongCheckRoom {
    public static void main(String[] args) throws Exception {
        RoomManager m = new RoomManager();
        Room r = m.createOnline("xiangqi", "青岚", 0);
        Room.Seat guest = m.join(r.code, "白露");
        Xiangqi xq = (Xiangqi) r.game;
        Xiangqi.State st = (Xiangqi.State) r.state;
        for (int i = 0; i < 10; i++) for (int c = 0; c < 9; c++) st.board[i][c] = null;
        st.board[0][4] = "bK"; st.board[0][0] = "rR"; st.board[9][4] = "rK"; st.board[5][4] = "rP";
        st.turn = 'b';
        int warnCount = 0, warnAtStep = -1, lastNid = 0;
        for (int i = 0; i < 30 && !"over".equals(r.status); i++) {
            boolean blackTurn = "b".equals(xq.turn(r.state));
            Room.Seat seat = blackTurn ? guest : r.host;
            int k = i / 2;
            int fromRow = k % 2, toRow = 1 - fromRow;
            Map<String, Object> mv = new LinkedHashMap<String, Object>();
            if (blackTurn) {
                mv.put("from", new int[]{fromRow, 4});
                mv.put("to", new int[]{toRow, 4});
            } else {
                mv.put("from", new int[]{fromRow, 0});
                mv.put("to", new int[]{toRow, 0});
            }
            Map<String, Object> action = new LinkedHashMap<String, Object>();
            action.put("type", "move");
            action.put("move", mv);
            m.handleAction(r, seat.token, action);
            if (r.notice != null) {
                int nid = ((Number) r.notice.get("id")).intValue();
                if (nid > lastNid) {
                    lastNid = nid;
                    if (Boolean.TRUE.equals(r.notice.get("warn"))) {
                        warnCount++;
                        warnAtStep = i + 1;
                        System.out.println("WARN step " + (i + 1) + " -> " + r.notice);
                    }
                }
            }
        }
        System.out.println("warnCount=" + warnCount + " warnAtStep=" + warnAtStep);
        System.out.println("status=" + r.status + " winner=" + xq.winner(r.state) + " reason=" + xq.reason(r.state));
        String snap = m.snapshot(r);
        System.out.println("snap winner b: " + snap.contains("\"winner\":\"b\"") + " | has longCheck: " + snap.contains("\"longCheck\""));
        System.exit(0);
    }
}
