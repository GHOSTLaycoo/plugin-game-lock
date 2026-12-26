package blog.gamelock.game;

import java.util.Locale;

/** 文章只保存难度档位。具体的关卡参数和提示策略由各游戏解释。 */
public enum GameDifficulty {
    EASY, NORMAL, HARD;

    public static GameDifficulty parse(String value) {
        if (value == null) {
            return NORMAL;
        }
        return switch (value.strip().toLowerCase(Locale.ROOT)) {
            case "easy" -> EASY;
            case "hard" -> HARD;
            default -> NORMAL;
        };
    }
}
