package blog.gamelock.game;

/**
 * 每种游戏提供一个无状态的 Spring 组件。游戏代码同时用于文章配置和前端模块文件名。
 * 验关时只使用服务端保留的关卡及提交的操作，不信任客户端自报的结果。
 */
public interface GameStrategy {
    String getCode();

    String getName();

    GameChallenge createChallenge(GameDifficulty difficulty);

    boolean verify(GameSession session, GameSubmission submission);

    /** tiles 是游戏自行编码的公开初始状态，保留原有 v2 响应字段。 */
    record GameChallenge(String tiles, boolean hints, TurnGame match) {
        // 一次性提交的游戏不需要保存对局。match 只在服务端使用，不返回给浏览器。
        public GameChallenge(String tiles, boolean hints) {
            this(tiles, hints, null);
        }
    }

    /** 将具体玩法及难度绑定到本局，随机模式验关时不可再次抽取游戏。 */
    record GameSession(GameStrategy strategy, GameDifficulty difficulty, GameChallenge challenge) {
    }

    /** 操作的格式、长度、合法性由具体游戏决定。 */
    record GameSubmission(String moves) {
    }
}
