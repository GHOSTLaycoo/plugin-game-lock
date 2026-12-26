package blog.gamelock.game;

import java.util.concurrent.ThreadLocalRandom;

/** 两个 3×3 游戏共用的格子编号及输入限制，其他游戏无需依赖这些规则。 */
final class GridPuzzle {
    static final int SIDE = 3;
    static final int SIZE = SIDE * SIDE;
    private static final int MAX_MOVE_LENGTH = 200;

    private GridPuzzle() {
    }

    /** 选取不同格子，留一个位置用于排序游戏的交换基准。 */
    static int chooseTiles(int count) {
        if (count < 1 || count >= SIZE) {
            throw new IllegalArgumentException("打乱步数必须在 1 到 8 之间");
        }
        int mask = 0;
        while (Integer.bitCount(mask) < count) {
            mask |= 1 << ThreadLocalRandom.current().nextInt(SIZE);
        }
        return mask;
    }

    static boolean validMoves(String moves) {
        if (moves == null || moves.isEmpty() || moves.length() > MAX_MOVE_LENGTH) {
            return false;
        }
        for (int i = 0; i < moves.length(); i++) {
            int tile = moves.charAt(i) - '0';
            if (tile < 0 || tile >= SIZE) {
                return false;
            }
        }
        return true;
    }
}
