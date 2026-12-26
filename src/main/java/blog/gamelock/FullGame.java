package blog.gamelock;

import blog.gamelock.game.GameRegistry;
import blog.gamelock.game.GameStrategy.GameChallenge;
import blog.gamelock.game.GameStrategy.GameSession;
import blog.gamelock.game.GameStrategy.GameSubmission;
import blog.gamelock.game.TurnGame.Turn;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 全文锁的关卡和通关凭据只在当前插件实例内有效。
 * 两张表按插入顺序淘汰旧记录，各自限量，避免新关卡挤掉已通关的读者。
 */
@Service
public class FullGame {
    private static final int CAPACITY = 8_192;
    private static final Duration ROUND_TTL = Duration.ofMinutes(30);

    private final LinkedHashMap<String, Round> rounds = new LinkedHashMap<>();
    private final LinkedHashMap<String, Pass> passes = new LinkedHashMap<>();
    private final GameRegistry registry;
    private final LongSupplier nanoTime;

    @Autowired
    public FullGame(GameRegistry registry) {
        this(registry, System::nanoTime);
    }

    // 使用单调时钟，测试时可以直接推进时间，无需等待实际过期。
    FullGame(GameRegistry registry, LongSupplier nanoTime) {
        this.registry = registry;
        this.nanoTime = nanoTime;
    }

    /** 仅返回游戏公开的关卡参数。服务端的策略对象、文章配置和凭据不参与序列化。 */
    public record Board(String id, String game, String name, String tiles, boolean hints) {
    }

    private record Round(LockRules rules, GameSession session, long startedAt) {
    }

    private record Pass(LockRules rules, long unlockedAt) {
    }

    Optional<Board> start(LockRules rules) {
        return registry.resolve(rules.game()).map(strategy -> {
            GameChallenge challenge = strategy.createChallenge(rules.difficulty());
            var session = new GameSession(strategy, rules.difficulty(), challenge);
            String id = UUID.randomUUID().toString();
            synchronized (this) {
                if (rounds.size() >= CAPACITY) {
                    rounds.pollFirstEntry();
                }
                rounds.put(id, new Round(rules, session, nanoTime.getAsLong()));
            }
            return new Board(id, strategy.getCode(), strategy.getName(),
                challenge.tiles(), challenge.hints());
        });
    }

    private synchronized Round currentRound(LockRules rules, String id) {
        Round round = rounds.get(id);
        if (round == null || !rules.equals(round.rules())) {
            return null;
        }
        if (nanoTime.getAsLong() - round.startedAt() >= ROUND_TTL.toNanos()) {
            rounds.remove(id);
            return null;
        }
        return round;
    }

    // 棋力推演只占用当前棋局的锁，不阻塞其他文章发题、验关和读取凭据。
    Turn play(LockRules rules, String id, String move) {
        Round round = currentRound(rules, id);
        if (round == null || round.session().challenge().match() == null) {
            return null;
        }
        return round.session().challenge().match().play(move);
    }

    /** 验证、消费关卡和签发凭据必须原子完成，防止重复提交产生多份凭据。 */
    synchronized String verify(LockRules rules, String id, String moves) {
        Round round = currentRound(rules, id);
        if (round == null) {
            return null;
        }
        GameSession session = round.session();
        if (!session.strategy().verify(session, new GameSubmission(moves))) {
            return null;
        }

        rounds.remove(id);
        String token = UUID.randomUUID().toString();
        if (passes.size() >= CAPACITY) {
            passes.pollFirstEntry();
        }
        passes.put(token, new Pass(rules, nanoTime.getAsLong()));
        return token;
    }

    /** 解锁时效从验关成功开始，刷新文章不延长有效期。 */
    synchronized boolean unlocked(LockRules rules, String token) {
        Pass pass = passes.get(token);
        if (pass == null || !rules.equals(pass.rules())) {
            return false;
        }
        if (nanoTime.getAsLong() - pass.unlockedAt() >= rules.unlockDuration().toNanos()) {
            passes.remove(token);
            return false;
        }
        return true;
    }
}
