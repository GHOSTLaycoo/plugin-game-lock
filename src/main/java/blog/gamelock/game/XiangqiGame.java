package blog.gamelock.game;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 连将残局。题谱由离线求解器逐步验证，在线对局无需搜索。 */
@Component
@Order(40)
public final class XiangqiGame implements GameStrategy {
    private final Map<Integer, List<Puzzle>> puzzles;

    public XiangqiGame() {
        var stream = XiangqiGame.class.getResourceAsStream("/xiangqi.txt");
        if (stream == null) throw new IllegalStateException("缺少象棋题库");
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.US_ASCII))) {
            puzzles = reader.lines().map(Puzzle::parse)
                .collect(Collectors.groupingBy(p -> p.steps().size()));
        } catch (IOException e) {
            throw new UncheckedIOException("读取象棋题库失败", e);
        }
    }

    @Override
    public String getCode() {
        return "xiangqi";
    }

    @Override
    public String getName() {
        return "中国象棋残局";
    }

    @Override
    public GameChallenge createChallenge(GameDifficulty difficulty) {
        int limit = switch (difficulty) {
            case EASY -> 1;
            case NORMAL -> 3;
            case HARD -> 5;
        };
        var pool = puzzles.get(limit);
        return pool.get(ThreadLocalRandom.current().nextInt(pool.size())).challenge();
    }

    @Override
    public boolean verify(GameSession session, GameSubmission submission) {
        return "finish".equals(submission.moves()) && session.challenge().match().won();
    }

    // 每步依次记录正解、黑方应手（-1 表示将死）、其他合法将军着法。
    record Step(int solution, int reply, List<Integer> checks) {
        static Step parse(String text) {
            var moves = Arrays.stream(text.split(",")).map(Integer::valueOf).toList();
            var checks = java.util.stream.IntStream.range(0, moves.size())
                .filter(i -> i != 1).mapToObj(moves::get).sorted().toList();
            return new Step(moves.getFirst(), moves.get(1), checks);
        }
    }

    record Puzzle(String board, List<Step> steps) {
        static Puzzle parse(String row) {
            String[] fields = row.split(" ");
            var steps = Arrays.stream(fields).skip(2).map(Step::parse).toList();
            if (steps.size() != Integer.parseInt(fields[0]) || fields[1].length() != 90) {
                throw new IllegalArgumentException("象棋题谱格式错误");
            }
            return new Puzzle(fields[1], steps);
        }

        GameChallenge challenge() {
            // 只公开当前可将军的走法，顺序与正解无关。
            String tiles = board + ":" + steps.size() + ":" + steps.getFirst().checks();
            return new GameChallenge(tiles, steps.size() < 5, new Match(steps));
        }
    }

    private static final class Match implements TurnGame {
        private final List<Step> steps;
        private int index;
        private int revision;
        private int hints;
        private int undos;
        private volatile Outcome outcome = Outcome.PLAYING;

        Match(List<Step> steps) {
            this.steps = steps;
            hints = steps.size() == 5 ? 0 : 1;
            undos = steps.size() == 3 ? 2 : 0;
        }

        @Override
        public boolean won() {
            return outcome == Outcome.WON;
        }

        // 每次操作递增版本，重置、悔棋后也不接受旧请求。走法编码为起点 × 100 + 终点。
        @Override
        public synchronized Turn play(String move) {
            String prefix = revision + ":";
            if (won() || move == null || !move.startsWith(prefix)) return null;
            String action = move.substring(prefix.length());
            Step step = steps.get(index);
            int reply = -1;
            if ("reset".equals(action)) {
                index = 0;
                outcome = Outcome.PLAYING;
            } else if ("undo".equals(action) && undos > 0 && (index > 0 || outcome == Outcome.LOST)) {
                if (outcome == Outcome.PLAYING) index--;
                undos--;
                outcome = Outcome.PLAYING;
            } else if (outcome != Outcome.PLAYING) {
                return null;
            } else if ("hint".equals(action) && hints > 0) {
                hints--;
                reply = step.solution();
            } else if (action.matches("[0-9]{1,4}") && step.checks().contains(Integer.valueOf(action))) {
                if (Integer.parseInt(action) != step.solution()) {
                    outcome = Outcome.LOST;
                } else {
                    reply = step.reply();
                    if (++index == steps.size()) outcome = Outcome.WON;
                }
            } else {
                return null;
            }
            revision++;
            return new Turn(reply, outcome,
                outcome == Outcome.PLAYING ? steps.get(index).checks() : List.of());
        }
    }
}
