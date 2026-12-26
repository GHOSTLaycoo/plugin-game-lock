package blog.gamelock.game;

import static blog.gamelock.game.GomokuMatch.BLACK;
import static blog.gamelock.game.GomokuMatch.WHITE;
import static blog.gamelock.game.GomokuMoves.WIN;

import blog.gamelock.game.GomokuMoves.Move;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** 三档共用同一套攻防和对弈搜索。只有实际落子时抽样，推演期间不引入随机误差。 */
final class GomokuAi {
    private static final int NORMAL_DEFENSE_PERCENT = 30;
    private final IntUnaryOperator draw;

    GomokuAi(IntUnaryOperator draw) {
        this.draw = draw;
    }

    private record Choice(int cell, int score) {
    }

    int choose(int[] board, GameDifficulty difficulty) {
        GomokuSkill skill = GomokuSkill.forLevel(difficulty);
        List<Move> moves = GomokuMoves.rank(board, WHITE, skill.width());
        // 直接成五、唯一防点和仅余一格的局面不允许随机换招。
        if (moves.size() == 1 || moves.getFirst().urgent()) {
            return moves.getFirst().cell();
        }
        var choices = new ArrayList<Choice>(moves.size());
        for (Move move : moves) {
            int score = evaluate(board, WHITE, move, skill.depth(), skill);
            choices.add(new Choice(move.cell(), score));
        }
        choices.sort(Comparator.comparingInt(Choice::score).reversed());
        return pick(choices, skill);
    }

    private int pick(List<Choice> choices, GomokuSkill skill) {
        Choice best = choices.getFirst();
        int count = 1;
        int minimum = best.score() - skill.maxLoss();
        while (count < choices.size() && choices.get(count).score() >= minimum) {
            count++;
        }
        if (count == 1 || draw.applyAsInt(100) >= skill.alternativePercent()) {
            return best.cell();
        }
        return choices.get(1 + draw.applyAsInt(count - 1)).cell();
    }

    /** 从当前落子方看收益，扣除对方最强的反击。必胜分独立处理，避免被普通棋形分抵消。 */
    private int evaluate(int[] board, int player, Move move, int depth, GomokuSkill skill) {
        if (move.wins()) {
            return WIN;
        }
        if (depth == 1 && skill.forcingPairs() == 0) {
            // 简单档只看到当前一步。普通档的第二层站在玩家一方，兼顾进攻和防守。
            return move.value(skill.depth() == 1 ? skill.strength() : 100);
        }
        int opponent = player == WHITE ? BLACK : WHITE;
        board[move.cell()] = player;
        try {
            if (depth == 1) {
                return canForceWin(board, opponent, skill.forcingPairs(), skill.width())
                    ? -WIN : move.value();
            }
            int response = -WIN;
            List<Move> replies = GomokuMoves.rank(board, opponent, skill.width());
            if (replies.isEmpty()) {
                return 0;
            }
            for (Move reply : replies) {
                response = Math.max(response, evaluate(board, opponent, reply, depth - 1, skill));
                if (response == WIN) {
                    return -WIN;
                }
            }
            if (response == -WIN) {
                return WIN;
            }
            if (skill.depth() == 2) {
                // 普通档只部分考虑远期威胁，降低反击估值，避免每手都抢攻或封路。
                return move.value(NORMAL_DEFENSE_PERCENT) - response / 2;
            }
            return move.value() - response;
        } finally {
            board[move.cell()] = 0;
        }
    }

    /**
     * 困难档在常规搜索末端只延伸连续冲四。每次仅在对手被迫堵住唯一胜点时继续，
     * 出现两个胜点则已无法同时防守。最多额外推演两组冲四与应对。
     */
    boolean canForceWin(int[] board, int attacker, int pairs, int width) {
        List<Move> attacks = GomokuMoves.rank(board, attacker, width);
        if (attacks.isEmpty()) {
            return false;
        }
        if (attacks.getFirst().wins()) {
            return true;
        }
        if (pairs == 0) {
            return false;
        }
        int defender = attacker == WHITE ? BLACK : WHITE;
        for (Move attack : attacks) {
            if (!attack.createsFour()) {
                continue;
            }
            board[attack.cell()] = attacker;
            try {
                List<Move> replies = GomokuMoves.rank(board, defender, 2);
                if (replies.isEmpty() || replies.getFirst().wins()) {
                    continue;
                }
                if (replies.size() > 1 && replies.get(1).blocksWin()) {
                    return true;
                }
                int block = replies.getFirst().cell();
                board[block] = defender;
                try {
                    if (canForceWin(board, attacker, pairs - 1, width)) {
                        return true;
                    }
                } finally {
                    board[block] = 0;
                }
            } finally {
                board[attack.cell()] = 0;
            }
        }
        return false;
    }
}
