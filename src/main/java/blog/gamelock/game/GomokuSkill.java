package blog.gamelock.game;

/**
 * 棋力是插件内的相对刻度。棋力越高，容许备选落点落后首选的分数越少。
 * depth 以单方落子为一层，width 是每层最多考虑的候选数。
 */
record GomokuSkill(int strength, int depth, int width, int alternativePercent, int forcingPairs) {
    private static final GomokuSkill EASY = new GomokuSkill(20, 1, 8, 40, 0);
    private static final GomokuSkill NORMAL = new GomokuSkill(45, 2, 5, 20, 0);
    private static final GomokuSkill HARD = new GomokuSkill(75, 4, 3, 5, 2);

    static GomokuSkill forLevel(GameDifficulty difficulty) {
        return switch (difficulty) {
            case EASY -> EASY;
            case NORMAL -> NORMAL;
            case HARD -> HARD;
        };
    }

    int maxLoss() {
        // 以单个己方棋子所在窗口的基础分 4 为单位，限制随机换招的损失。
        return (100 - strength) * 4;
    }
}
