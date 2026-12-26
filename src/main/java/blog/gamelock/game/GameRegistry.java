package blog.gamelock.game;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/** 后台选项、指定游戏和随机抽取共享同一批策略。列表顺序沿用 Spring 的 @Order。 */
@Component
public final class GameRegistry {
    private static final String RANDOM = "random";
    private static final Set<String> RESERVED = Set.of("off", RANDOM, "enabled");
    private final Map<String, GameStrategy> byCode;
    private final List<GameStrategy> pool;
    private final List<GameOption> options;

    public record GameOption(String code, String name) {
    }

    public GameRegistry(List<GameStrategy> strategies) {
        var index = new LinkedHashMap<String, GameStrategy>();
        for (GameStrategy strategy : strategies) {
            String code = strategy.getCode();
            if (code == null || !code.matches("[a-z][a-z0-9-]*") || RESERVED.contains(code)
                || index.putIfAbsent(code, strategy) != null) {
                throw new IllegalArgumentException("游戏标识无效、保留或重复：" + code);
            }
        }
        if (index.isEmpty()) {
            throw new IllegalArgumentException("游戏锁至少需要注册一种游戏");
        }
        byCode = Map.copyOf(index);
        pool = List.copyOf(index.values());
        options = pool.stream()
            .map(strategy -> new GameOption(strategy.getCode(), strategy.getName()))
            .toList();
    }

    public List<GameOption> options() {
        return options;
    }

    public Optional<GameStrategy> resolve(String code) {
        if (RANDOM.equals(code)) {
            return Optional.of(pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
        }
        // 早期版本用 enabled 表示默认九宫格，不能把缺失的游戏当成关闭锁。
        return Optional.ofNullable(byCode.get("enabled".equals(code) ? "lights" : code));
    }
}
