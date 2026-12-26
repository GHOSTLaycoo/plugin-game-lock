package blog.gamelock;

import blog.gamelock.game.GameDifficulty;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import run.halo.app.core.extension.content.Post;

/**
 * 文章配置快照。文章名和保存时生成的 revision 都参与相等性比较，
 * 因而凭据不能跨文章使用，重新保存配置也会使旧关卡和凭据失效。
 */
record LockRules(String key, String game, GameDifficulty difficulty, int minutes,
                 String message, String revision) {
    private static final String OFF = "off";
    private static final String DEFAULT_MINUTES = "60";
    private static final Set<String> ALLOWED_MINUTES = Set.of("10", DEFAULT_MINUTES, "1440", "10080");

    /** Halo 的文章元数据按字符串存储，与后台表单的字段名和可选值保持一致。 */
    static LockRules read(Post post) {
        var metadata = post.getMetadata();
        Map<String, String> annotations = metadata.getAnnotations();
        if (annotations == null) {
            annotations = Map.of();
        }
        String minutes = annotations.getOrDefault("gameLockMinutes", DEFAULT_MINUTES);
        return new LockRules(
            metadata.getName(),
            annotations.getOrDefault("gameLock", OFF),
            GameDifficulty.parse(annotations.get("gameLockLevel")),
            Integer.parseInt(ALLOWED_MINUTES.contains(minutes) ? minutes : DEFAULT_MINUTES),
            annotations.getOrDefault("gameLockMessage", "").strip(),
            annotations.getOrDefault("gameLockRevision", "")
        );
    }

    boolean enabled() {
        return !OFF.equals(game);
    }

    Duration unlockDuration() {
        return Duration.ofMinutes(minutes);
    }

    String successMessage() {
        return message.isBlank() ? "挑战成功，已解锁全文！" : message;
    }
}
