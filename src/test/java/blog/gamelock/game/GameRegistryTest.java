package blog.gamelock.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class GameRegistryTest {
    @Test
    void keepsCatalogOrderAndRejectsUnknownGames() {
        var lights = new LightsGame();
        var sort = new NumberSortGame();
        var registry = new GameRegistry(List.of(lights, sort));
        assertEquals(List.of("lights", "sort"),
            registry.options().stream().map(GameRegistry.GameOption::code).toList());
        assertSame(lights, registry.resolve("enabled").orElseThrow());
        assertSame(sort, registry.resolve("sort").orElseThrow());
        assertTrue(registry.resolve("missing").isEmpty());
        assertTrue(registry.resolve("off").isEmpty());
    }

    @Test
    void rejectsDuplicateCodesAndEmptyPools() {
        assertThrows(IllegalArgumentException.class, () -> new GameRegistry(List.of()));
        assertThrows(IllegalArgumentException.class,
            () -> new GameRegistry(List.of(new LightsGame(), new LightsGame())));
    }

    @Test
    void lightTapsNeverWrapAcrossRows() {
        assertEquals(0b000_001_011, LightsGame.tap(0, 0));
        assertEquals(0b000_100_110, LightsGame.tap(0, 2));
        assertEquals(0b010_111_010, LightsGame.tap(0, 4));
    }
}
