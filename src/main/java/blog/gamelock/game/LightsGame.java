package blog.gamelock.game;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 九宫格用九位位图表示亮灯情况，最低位为左上角。 */
@Component
@Order(10)
public final class LightsGame implements GameStrategy {
    private static final int ALL_ON = (1 << GridPuzzle.SIZE) - 1;

    @Override
    public String getCode() {
        return "lights";
    }

    @Override
    public String getName() {
        return "点亮九宫格";
    }

    @Override
    public GameChallenge createChallenge(GameDifficulty difficulty) {
        int flips = switch (difficulty) {
            case EASY -> 2;
            case NORMAL -> 4;
            case HARD -> 6;
        };
        int mask = GridPuzzle.chooseTiles(flips);
        int board = ALL_ON;
        for (int tile = 0; tile < GridPuzzle.SIZE; tile++) {
            if ((mask & (1 << tile)) != 0) {
                board = tap(board, tile);
            }
        }
        return new GameChallenge(Integer.toString(board), difficulty != GameDifficulty.HARD);
    }

    /** 只翻转自身和上下左右，不能从一行的末尾跨到下一行。 */
    static int tap(int board, int tile) {
        int side = GridPuzzle.SIDE;
        for (int index = 0; index < GridPuzzle.SIZE; index++) {
            int rowDistance = Math.abs(index / side - tile / side);
            int columnDistance = Math.abs(index % side - tile % side);
            if (rowDistance + columnDistance <= 1) {
                board ^= 1 << index;
            }
        }
        return board;
    }

    @Override
    public boolean verify(GameSession session, GameSubmission submission) {
        String moves = submission.moves();
        if (!GridPuzzle.validMoves(moves)) {
            return false;
        }
        int board = Integer.parseInt(session.challenge().tiles());
        for (int i = 0; i < moves.length(); i++) {
            board = tap(board, moves.charAt(i) - '0');
        }
        return board == ALL_ON;
    }
}
