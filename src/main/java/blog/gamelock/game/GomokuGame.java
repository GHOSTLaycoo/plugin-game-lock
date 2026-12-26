package blog.gamelock.game;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntUnaryOperator;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 自由五子棋。玩家执黑先行，五连及长连都算胜利，无禁手。 */
@Component
@Order(30)
public final class GomokuGame implements GameStrategy {
    private final GomokuAi ai;

    public GomokuGame() {
        this(bound -> ThreadLocalRandom.current().nextInt(bound));
    }

    /** 允许对局回放和棋力测试注入可复现的随机序列。 */
    public GomokuGame(IntUnaryOperator draw) {
        this.ai = new GomokuAi(draw);
    }

    @Override
    public String getCode() {
        return "gomoku";
    }

    @Override
    public String getName() {
        return "五子棋";
    }

    @Override
    public GameChallenge createChallenge(GameDifficulty difficulty) {
        return new GameChallenge(Integer.toString(GomokuMatch.SIDE), false,
            new GomokuMatch(difficulty, ai));
    }

    @Override
    public boolean verify(GameSession session, GameSubmission submission) {
        // 只能兑换本局已经达成的胜利。客户端无法通过自报棋谱伪造电脑落子。
        return "finish".equals(submission.moves()) && session.challenge().match().won();
    }
}
