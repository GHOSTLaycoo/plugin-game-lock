package blog.gamelock.game;

import static blog.gamelock.game.GomokuMatch.BLACK;
import static blog.gamelock.game.GomokuMatch.SIDE;
import static blog.gamelock.game.GomokuMatch.SIZE;
import static blog.gamelock.game.GomokuMatch.WHITE;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import blog.gamelock.game.TurnGame.Outcome;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class GomokuTest {
    private final GomokuAi best = new GomokuAi(bound -> bound - 1);
    private final GomokuAi alternative = new GomokuAi(bound -> 0);

    @Test
    void standardBoardAcceptsTheLastIntersection() {
        assertEquals(15, SIDE);
        assertEquals(225, SIZE);
        var match = new GomokuMatch(GameDifficulty.NORMAL, best);
        assertNull(match.play("0:225"));
        assertNotNull(match.play("0:224"));
        assertNull(match.play("1:224"));
    }

    @Test
    void recognizesBothDiagonalsRowsColumnsAndOverlinesWithoutWrapping() {
        for (int stride : new int[]{1, SIDE, SIDE - 1, SIDE + 1}) {
            int[] board = new int[SIZE];
            int start = stride == SIDE - 1 ? SIDE - 1 : 0;
            for (int i = 0; i < 6; i++) {
                board[start + stride * i] = BLACK;
            }
            assertEquals(6, GomokuMatch.winningLine(board, start + stride * 2).size());
        }
        assertTrue(GomokuMatch.winningLine(board(12, 13, 14, 15, 16), 14).isEmpty());
    }

    @Test
    void everyLevelTakesAWinAndBlocksBrokenFoursBeforeSampling() {
        int[] position = board(0, 1, 3, 4);
        for (GameDifficulty level : GameDifficulty.values()) {
            assertEquals(2, alternative.choose(position, level));
        }
        for (int cell : new int[]{15, 16, 18, 19}) {
            position[cell] = WHITE;
        }
        for (GameDifficulty level : GameDifficulty.values()) {
            assertEquals(17, alternative.choose(position, level));
        }
    }

    @Test
    void hardAnticipatesDoubleThreeAndRestoresTheSearchBoard() {
        // 黑棋在中心补一手即可制造横竖双活三。普通档可换招，困难档即使尝试换招也会先抢中心。
        int[] position = board(111, 113, 97, 127);
        position[0] = position[1] = position[190] = WHITE;
        int[] original = position.clone();
        assertNotEquals(112, alternative.choose(position, GameDifficulty.NORMAL));
        assertEquals(112, alternative.choose(position, GameDifficulty.HARD));
        assertArrayEquals(original, position);
    }

    @Test
    void acceptsOnlyOneMovePerTurnAndRejectsOccupiedCells() throws Exception {
        var match = new GomokuMatch(GameDifficulty.EASY, best);
        assertNull(match.play(null));
        for (String invalid : List.of("", "0", "1:13", "0:-1", "0:225", "0:12345", "0:0:0")) {
            assertNull(match.play(invalid));
        }
        try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = workers.submit(() -> match.play("0:60"));
            var second = workers.submit(() -> match.play("0:61"));
            var a = first.get();
            var b = second.get();
            assertNotEquals(a == null, b == null);
            assertNull(match.play(a == null ? "1:61" : "1:60"));
            assertNull(match.play("1:" + (a == null ? b : a).reply()));
        }
    }

    @Test
    void lossIsTerminalUntilReset() {
        var match = new GomokuMatch(GameDifficulty.NORMAL, best);
        var moves = List.of(0, 2, 4, 6, 8, 10, 12);
        for (int i = 0; i < moves.size(); i++) {
            var turn = match.play(i + ":" + moves.get(i));
            assertEquals(i == moves.size() - 1 ? Outcome.LOST : Outcome.PLAYING, turn.outcome());
        }
        assertFalse(match.won());
        assertNull(match.play("7:14"));
        assertEquals(Outcome.PLAYING, match.play("reset").outcome());
        assertNotNull(match.play("0:0"));
    }

    @Test
    void samplingThresholdsMatchEachLevelOnAnOpenBoard() {
        int[] opening = board(112);
        int[] original = opening.clone();
        for (GameDifficulty level : GameDifficulty.values()) {
            int threshold = switch (level) {
                case EASY -> 40;
                case NORMAL -> 20;
                case HARD -> 5;
            };
            int first = best.choose(opening, level);
            var justBelow = new GomokuAi(bound -> bound == 100 ? threshold - 1 : 0);
            var atThreshold = new GomokuAi(bound -> bound == 100 ? threshold : 0);
            assertNotEquals(first, justBelow.choose(opening, level));
            assertEquals(first, atThreshold.choose(opening, level));
            assertArrayEquals(original, opening);
        }
    }

    @Test
    void forcingSearchFindsOpenFourButRespectsImmediateCounterWin() {
        int[] position = board(0, 2, 5, 7);
        position[111] = position[112] = position[113] = WHITE;
        int[] original = position.clone();
        assertFalse(best.canForceWin(position, WHITE, 0, 3));
        assertTrue(best.canForceWin(position, WHITE, 2, 3));
        assertArrayEquals(original, position);
        position[1] = position[3] = BLACK;
        assertFalse(best.canForceWin(position, WHITE, 2, 3));
    }

    private int[] board(int... black) {
        int[] board = new int[SIZE];
        for (int cell : black) {
            board[cell] = BLACK;
        }
        return board;
    }
}
