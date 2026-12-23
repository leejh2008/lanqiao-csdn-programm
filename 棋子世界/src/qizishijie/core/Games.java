package qizishijie.core;

import java.util.ArrayList;
import java.util.List;

import qizishijie.games.Chess;
import qizishijie.games.Draughts;
import qizishijie.games.Go;
import qizishijie.games.Gomoku;
import qizishijie.games.Xiangqi;

/** 棋种注册表。 */
public final class Games {
    private Games() {}

    public static List<Game> all() {
        List<Game> list = new ArrayList<Game>();
        list.add(new Gomoku());
        list.add(new Xiangqi());
        list.add(new Chess());
        list.add(new Go());
        list.add(new Draughts());
        return list;
    }

    public static Game byId(String id) {
        for (Game g : all()) {
            if (g.id().equals(id)) return g;
        }
        return null;
    }
}
