package blog.gamelock.game;

import static blog.gamelock.game.GomokuMatch.DIRECTIONS;
import static blog.gamelock.game.GomokuMatch.SIZE;
import static blog.gamelock.game.GomokuMatch.TARGET;
import static blog.gamelock.game.GomokuMatch.offset;

import java.util.ArrayList;
import java.util.List;

/** 按连续五格统计双方可能成五的位置，包括断四。预先枚举窗口，避免在每层搜索中重复计算坐标。 */
final class GomokuMoves {
    static final int WIN = 1_000_000;
    private static final int[] WEIGHTS = {0, 4, 30, 180, WIN};
    private static final List<int[]> WINDOWS = windows();

    private GomokuMoves() {
    }

    private static List<int[]> windows() {
        List<int[]> windows = new ArrayList<>();
        for (int cell = 0; cell < SIZE; cell++) {
            for (int[] direction : DIRECTIONS) {
                if (offset(cell, direction, TARGET - 1) < 0) {
                    continue;
                }
                int[] window = new int[TARGET];
                for (int i = 0; i < TARGET; i++) {
                    window[i] = offset(cell, direction, i);
                }
                windows.add(window);
            }
        }
        return List.copyOf(windows);
    }

    record Move(int cell, int attack, int defense, boolean createsFour) {
        boolean wins() {
            return attack >= WIN;
        }

        boolean blocksWin() {
            return defense >= WIN;
        }

        boolean urgent() {
            return wins() || blocksWin();
        }

        int value() {
            return value(75);
        }

        int value(int defensePercent) {
            // 堵四是必走的应对，不能再把对方的必胜分算作己方的进攻收益。
            return blocksWin() ? attack : attack + defense * defensePercent / 100;
        }

        int priority() {
            if (wins()) {
                return 2 * WIN;
            }
            return blocksWin() ? WIN + attack : value();
        }
    }

    /** 先对全盘评分再截取候选，保证即便在棋盘边缘也不会漏掉抢五和堵四。 */
    static List<Move> rank(int[] board, int player, int width) {
        int[] attack = new int[SIZE];
        int[] defense = new int[SIZE];
        boolean[] four = new boolean[SIZE];
        for (int[] window : WINDOWS) {
            int own = 0;
            int other = 0;
            for (int cell : window) {
                if (board[cell] == player) {
                    own++;
                } else if (board[cell] != 0) {
                    other++;
                }
            }
            if ((own > 0 && other > 0) || own + other == 0) {
                continue;
            }
            for (int cell : window) {
                if (board[cell] == 0) {
                    attack[cell] += WEIGHTS[own];
                    defense[cell] += WEIGHTS[other];
                    four[cell] |= own == TARGET - 2;
                }
            }
        }
        var top = new ArrayList<Move>(width + 1);
        for (int i = 0; i < SIZE; i++) {
            if (board[i] != 0) {
                continue;
            }
            var move = new Move(i, attack[i], defense[i], four[i]);
            int pos = top.size();
            while (pos > 0 && top.get(pos - 1).priority() < move.priority()) {
                pos--;
            }
            if (pos < width) {
                top.add(pos, move);
                if (top.size() > width) {
                    top.removeLast();
                }
            }
        }
        if (!top.isEmpty() && top.getFirst().urgent()) {
            top.removeIf(move -> !move.urgent());
        }
        return top;
    }
}
