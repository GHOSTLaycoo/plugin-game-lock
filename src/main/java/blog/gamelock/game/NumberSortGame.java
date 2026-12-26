package blog.gamelock.game;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 数字排序的难度取决于复原排列所需的交换次数。 */
@Component
@Order(20)
public final class NumberSortGame implements GameStrategy {
    private static final String SORTED_DIGITS = "123456789";

    @Override
    public String getCode() {
        return "sort";
    }

    @Override
    public String getName() {
        return "数字排序";
    }

    @Override
    public GameChallenge createChallenge(GameDifficulty difficulty) {
        int swaps = switch (difficulty) {
            case EASY -> 2;
            case NORMAL -> 4;
            case HARD -> 6;
        };
        int mask = GridPuzzle.chooseTiles(swaps);
        // 让所有选中的数字依次与同一位置交换，形成长度为 swaps + 1 的环。
        int pivot = Integer.numberOfTrailingZeros(~mask);
        char[] digits = SORTED_DIGITS.toCharArray();
        for (int tile = 0; tile < GridPuzzle.SIZE; tile++) {
            if ((mask & (1 << tile)) != 0) {
                swap(digits, pivot, tile);
            }
        }
        return new GameChallenge(new String(digits), difficulty != GameDifficulty.HARD);
    }

    private static void swap(char[] digits, int first, int second) {
        char saved = digits[first];
        digits[first] = digits[second];
        digits[second] = saved;
    }

    @Override
    public boolean verify(GameSession session, GameSubmission submission) {
        String moves = submission.moves();
        // 每次交换占两个下标，末尾的单次选中不能算作一步。
        if (!GridPuzzle.validMoves(moves) || moves.length() % 2 != 0) {
            return false;
        }
        char[] digits = session.challenge().tiles().toCharArray();
        for (int i = 0; i < moves.length(); i += 2) {
            swap(digits, moves.charAt(i) - '0', moves.charAt(i + 1) - '0');
        }
        return SORTED_DIGITS.equals(new String(digits));
    }
}
