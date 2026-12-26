package qizishijie.core;

import java.util.ArrayList;
import java.util.List;

import qizishijie.games.Chess;
import qizishijie.games.CnCheckers;
import qizishijie.games.Connect4;
import qizishijie.games.DouShouQi;
import qizishijie.games.DotsAndBoxes;
import qizishijie.games.Draughts;
import qizishijie.games.Feixingqi;
import qizishijie.games.Go;
import qizishijie.games.Gomoku;
import qizishijie.games.Junqi;
import qizishijie.games.Mancala;
import qizishijie.games.NineMens;
import qizishijie.games.Reversi;
import qizishijie.games.TicTacToe;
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
        list.add(new Reversi());
        list.add(new Connect4());
        list.add(new DouShouQi());
        list.add(new CnCheckers());
        list.add(new Junqi());
        list.add(new Feixingqi());
        list.add(new NineMens());
        list.add(new Mancala());
        list.add(new DotsAndBoxes());
        list.add(new TicTacToe());
        return list;
    }

    public static Game byId(String id) {
        for (Game g : all()) {
            if (g.id().equals(id)) return g;
        }
        return null;
    }
}
