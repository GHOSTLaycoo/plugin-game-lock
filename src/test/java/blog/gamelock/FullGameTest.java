package blog.gamelock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import blog.gamelock.game.GameDifficulty;
import blog.gamelock.game.GameRegistry;
import blog.gamelock.game.GameStrategy;
import blog.gamelock.game.GomokuGame;
import blog.gamelock.game.LightsGame;
import blog.gamelock.game.NumberSortGame;
import blog.gamelock.game.TurnGame.Outcome;
import blog.gamelock.game.XiangqiGame;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class FullGameTest {
    private final GameRegistry registry = new GameRegistry(
        List.of(new LightsGame(), new NumberSortGame()));

    @Test
    void eachGameSupportsAllLevelsAndHonorsPostScopeAndRevision() {
        FullGame service = new FullGame(registry);
        for (String type : new String[]{"lights", "sort", "random"}) {
            for (GameDifficulty level : GameDifficulty.values()) {
                var rules = new LockRules("one", type, level, 10, "done", "1");
                var other = new LockRules("two", type, level, 10, "done", "1");
                var changed = new LockRules("one", type, level, 10, "done", "2");
                var round = service.start(rules).orElseThrow();
                assertEquals(level != GameDifficulty.HARD, round.hints());
                var sort = round.game().equals("sort");
                var moves = sort ? sort(round.tiles()) : light(Integer.parseInt(round.tiles()));
                int expectedSteps = switch (level) {
                    case EASY -> 2;
                    case NORMAL -> 4;
                    case HARD -> 6;
                };
                assertEquals(expectedSteps * (sort ? 2 : 1), moves.length());
                assertNull(service.verify(other, round.id(), moves));
                assertNull(service.verify(rules, round.id(), "00"));
                assertNull(service.verify(rules, round.id(), null));
                var token = service.verify(rules, round.id(), moves);
                assertNotNull(token);
                assertNull(service.verify(rules, round.id(), moves));
                assertTrue(service.unlocked(rules, token));
                assertFalse(service.unlocked(other, token));
                assertFalse(service.unlocked(changed, token));
            }
        }
    }

    @Test
    void roundExpiresAfterThirtyMinutesAndPassStartsAtVerification() {
        var now = new AtomicLong();
        var game = new FullGame(registry, now::get);
        var rules = new LockRules("one", "sort", GameDifficulty.NORMAL, 10, "", "1");
        var first = game.start(rules).orElseThrow();
        now.set(Duration.ofMinutes(30).toNanos());
        assertNull(game.verify(rules, first.id(), sort(first.tiles())));

        var second = game.start(rules).orElseThrow();
        now.addAndGet(Duration.ofMinutes(20).toNanos());
        String token = game.verify(rules, second.id(), sort(second.tiles()));
        assertNotNull(token);
        now.addAndGet(Duration.ofMinutes(10).toNanos() - 1);
        assertTrue(game.unlocked(rules, token));
        now.incrementAndGet();
        assertFalse(game.unlocked(rules, token));
    }

    @Test
    void rejectsMalformedMovesWithoutConsumingTheRound() {
        var game = new FullGame(registry);
        var rules = new LockRules("one", "sort", GameDifficulty.EASY, 10, "", "1");
        var round = game.start(rules).orElseThrow();
        String solution = sort(round.tiles());
        assertNull(game.verify(rules, "unknown", solution));
        for (String invalid : new String[]{"", "1", "09", "xx", "00".repeat(100) + solution}) {
            assertNull(game.verify(rules, round.id(), invalid));
        }
        assertNotNull(game.verify(rules, round.id(), solution));
    }

    @Test
    void randomUsesRegisteredGameWithoutAssumingAnyGridOrStepFormat() {
        // 独立测试策略以文字作为答案，验证公共流程不解释棋盘、步数或提示规则。
        GameStrategy example = new GameStrategy() {
            @Override
            public String getCode() {
                return "example";
            }

            @Override
            public String getName() {
                return "测试玩法";
            }

            @Override
            public GameChallenge createChallenge(GameDifficulty difficulty) {
                return new GameChallenge(difficulty.name(), true);
            }

            @Override
            public boolean verify(GameSession session, GameSubmission submission) {
                return session.difficulty() == GameDifficulty.HARD && "done".equals(submission.moves());
            }
        };
        var games = new GameRegistry(List.of(example));
        assertEquals("example", games.options().getFirst().code());
        var game = new FullGame(games);
        var rules = new LockRules("one", "random", GameDifficulty.HARD, 10, "", "1");
        var board = game.start(rules).orElseThrow();
        assertEquals("example", board.game());
        assertEquals("HARD", board.tiles());
        assertTrue(board.hints());
        assertNull(game.verify(rules, board.id(), "012"));
        assertNotNull(game.verify(rules, board.id(), "done"));
    }

    @Test
    void xiangqiUnlocksOnceAfterMate() {
        var game = new FullGame(new GameRegistry(List.of(new XiangqiGame())));
        for (String code : List.of("xiangqi", "random")) {
            var rules = new LockRules("one", code, GameDifficulty.EASY, 10, "", "1");
            var round = game.start(rules).orElseThrow();
            assertEquals("xiangqi", round.game());
            int solution = game.play(rules, round.id(), "0:hint").reply();
            assertNull(game.verify(rules, round.id(), "finish"));
            assertEquals(Outcome.WON, game.play(rules, round.id(), "1:" + solution).outcome());
            assertTrue(game.unlocked(rules, game.verify(rules, round.id(), "finish")));
            assertNull(game.verify(rules, round.id(), "finish"));
        }
    }

    @Test
    void gomokuIssuesOnePassOnlyAfterTheServerSeesAWin() {
        var now = new AtomicLong();
        // 固定抽样为首选，保证下方棋谱在不同测试运行中可重放。
        var games = new GameRegistry(List.of(new GomokuGame(bound -> bound - 1)));
        var game = new FullGame(games, now::get);
        var rules = new LockRules("one", "random", GameDifficulty.NORMAL, 10, "", "1");
        var changed = new LockRules("one", "random", GameDifficulty.HARD, 10, "", "2");
        var round = game.start(rules).orElseThrow();
        String id = round.id();
        assertEquals("gomoku", round.game());
        assertEquals("15", round.tiles());
        assertFalse(round.hints());
        assertNull(game.verify(rules, id, "finish"));
        assertNull(game.play(changed, id, "0:84"));

        // 一盘完整的普通档实战。只提交玩家的黑子，电脑走法完全由服务端决定。
        var moves = List.of(34, 64, 49, 50, 66, 18, 65, 63, 35, 77, 91);
        for (int turn = 0; turn < moves.size(); turn++) {
            var result = game.play(rules, id, turn + ":" + moves.get(turn));
            assertEquals(turn == moves.size() - 1 ? Outcome.WON : Outcome.PLAYING, result.outcome());
        }
        assertNull(game.play(rules, id, "reset"));
        assertNull(game.verify(changed, id, "finish"));
        assertNull(game.verify(rules, id, "invalid"));
        String token = game.verify(rules, id, "finish");
        assertNotNull(token);
        assertTrue(game.unlocked(rules, token));
        assertNull(game.verify(rules, id, "finish"));

        var expired = game.start(rules).orElseThrow();
        now.set(Duration.ofMinutes(30).toNanos());
        assertNull(game.play(rules, expired.id(), "0:60"));
    }

    private String sort(String tiles) {
        StringBuilder board = new StringBuilder(tiles);
        StringBuilder moves = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            int j = board.indexOf(String.valueOf(i + 1));
            if (j == i) {
                continue;
            }
            moves.append(i).append(j);
            board.setCharAt(j, board.charAt(i));
            board.setCharAt(i, (char) ('1' + i));
        }
        return moves.toString();
    }

    private String light(int start) {
        // 独立列出九个位置的翻转掩码，避免生成关卡与测试解法使用同一段实现。
        int[] taps = {11, 23, 38, 89, 186, 308, 200, 464, 416};
        for (int bits = 1; bits <= 511; bits++) {
            int state = start;
            StringBuilder moves = new StringBuilder();
            for (int i = 0; i < 9; i++) {
                if ((bits & (1 << i)) == 0) {
                    continue;
                }
                state ^= taps[i];
                moves.append(i);
            }
            if (state == 511) {
                return moves.toString();
            }
        }
        throw new AssertionError("Unsolvable board");
    }
}
