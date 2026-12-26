package blog.gamelock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import blog.gamelock.game.GameDifficulty;
import blog.gamelock.game.GameRegistry;
import blog.gamelock.game.LightsGame;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.Metadata;
import run.halo.app.theme.ReactivePostContentHandler.PostContentContext;

class LockHandlerTest {
    private final LockHandler handler = new LockHandler(
        new FullGame(new GameRegistry(List.of(new LightsGame()))));

    @Test
    void inactiveLockLeavesTheEntireArticleUnchanged() {
        String html = "<p>[game-lock:demo]</p><p>公开段落</p>";
        var context = PostContentContext.builder()
            .post(post(null))
            .raw("原始内容")
            .content(html)
            .build();

        handler.handle(context).block();
        assertEquals(html, context.getContent());
        assertEquals("原始内容", context.getRaw());
    }

    @Test
    void missingRequestNeverExposesLockedTextOrMedia() {
        var context = PostContentContext.builder()
            .post(post(Map.of("gameLock", "lights")))
            .raw("原始内容")
            .content("<p>隐藏段落</p><img src='/private.png'>")
            .build();

        handler.handle(context).block();
        assertEquals("", context.getRaw());
        assertFalse(context.getContent().contains("隐藏段落"));
        assertFalse(context.getContent().contains("private.png"));
        assertTrue(context.getContent().contains("data-full-lock=\"article\""));
        assertTrue(context.getContent().contains("data-layout=\"p8,m0\""));
    }

    @Test
    void invalidDurationFallsBackToOneHour() {
        var rules = LockRules.read(post(Map.of("gameLockMinutes", "-1", "gameLock", "sort")));
        assertTrue(rules.enabled());
        assertEquals(60, rules.minutes());
    }

    @Test
    void readsLegacyLowercaseLevelsAndDefaultsToNormal() {
        for (var level : GameDifficulty.values()) {
            String lower = level.name().toLowerCase(java.util.Locale.ROOT);
            assertEquals(level, LockRules.read(post(Map.of("gameLockLevel", lower))).difficulty());
            assertEquals(level, GameDifficulty.parse(level.name()));
        }
        assertEquals(GameDifficulty.NORMAL, LockRules.read(post(null)).difficulty());
        assertEquals(GameDifficulty.NORMAL, GameDifficulty.parse("unknown"));
    }

    private Post post(Map<String, String> annotations) {
        var metadata = new Metadata();
        metadata.setName("article");
        metadata.setAnnotations(annotations);
        var post = new Post();
        post.setMetadata(metadata);
        return post;
    }
}
