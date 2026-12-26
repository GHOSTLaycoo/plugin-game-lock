package blog.gamelock.game;

import static org.junit.jupiter.api.Assertions.*;

import blog.gamelock.game.GameStrategy.GameSession;
import blog.gamelock.game.GameStrategy.GameSubmission;
import blog.gamelock.game.TurnGame.Outcome;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

class XiangqiTest {
    @Test
    void everyPuzzleForcesMateAgainstAllDefensesAndHasNoShorterSolution() throws Exception {
        var seen = new HashSet<String>();
        var game = new XiangqiGame();
        try (var reader = new BufferedReader(new InputStreamReader(
            getClass().getResourceAsStream("/xiangqi.txt"), StandardCharsets.US_ASCII))) {
            for (String row : reader.lines().toList()) {
                var puzzle = XiangqiGame.Puzzle.parse(row);
                int depth = puzzle.steps().size();
                assertTrue(seen.add(puzzle.board()));
                var solver = new XiangqiSolver(puzzle.board());
                assertFalse(solver.checked(false));
                assertFalse(solver.checked(true));
                assertFalse(solver.canWin(depth - 1));
                assertEquals(row, depth + " " + puzzle.board() + solver.line(depth));
                var session = new GameSession(game, GameDifficulty.values()[depth / 2], puzzle.challenge());
                var match = session.challenge().match();
                var finish = new GameSubmission("finish");
                for (int i = 0; i < depth; i++) {
                    assertFalse(game.verify(session, finish));
                    var step = puzzle.steps().get(i);
                    var turn = match.play(i + ":" + step.solution());
                    assertEquals(step.reply(), turn.reply());
                    assertEquals(i == depth - 1 ? Outcome.WON : Outcome.PLAYING, turn.outcome());
                }
                assertTrue(game.verify(session, finish));
                assertFalse(game.verify(session, new GameSubmission("fake")));
                assertNull(match.play(depth + ":reset"));
            }
        }
        assertEquals(80, seen.size());
    }

    @Test
    void rejectsStaleMovesAndLimitsAssistanceAcrossResets() {
        var game = new XiangqiGame();
        var hard = game.createChallenge(GameDifficulty.HARD);
        assertFalse(hard.hints());
        assertNull(hard.match().play("0:hint"));
        assertTrue(game.createChallenge(GameDifficulty.EASY).tiles().contains(":1:"));
        var match = game.createChallenge(GameDifficulty.NORMAL).match();
        assertNull(match.play(null));
        assertNull(match.play("0:9999"));
        assertNull(match.play("0:undo"));
        var hint = match.play("0:hint");
        assertNull(match.play("0:" + hint.reply()));
        assertEquals(Outcome.PLAYING, match.play("1:" + hint.reply()).outcome());
        assertEquals(hint.line(), match.play("2:undo").line());
        int wrong = hint.line().stream().filter(m -> m != hint.reply()).findFirst().orElseThrow();
        assertEquals(Outcome.LOST, match.play("3:" + wrong).outcome());
        assertNull(match.play("4:" + hint.reply()));
        assertEquals(Outcome.PLAYING, match.play("4:undo").outcome());
        match.play("5:" + wrong);
        assertNull(match.play("6:undo"));
        assertEquals(hint.line(), match.play("6:reset").line());
        assertNull(match.play("7:hint"));
    }
}
