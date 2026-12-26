package blog.gamelock.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/** 棋盘以行优先的一维下标表示。每次请求完成一对黑白落子，最后一手可以只有黑子。 */
final class GomokuMatch implements TurnGame {
    static final int SIDE = 15;
    static final int SIZE = SIDE * SIDE;
    static final int BLACK = 1;
    static final int WHITE = 2;
    static final int TARGET = 5;
    static final int[][] DIRECTIONS = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
    // 225 个交叉点，最后一次黑棋落子可能是第 113 手（回合号 112）。
    private static final Pattern MOVE = Pattern.compile("[0-9]{1,3}:[0-9]{1,3}");

    private final int[] board = new int[SIZE];
    private final GameDifficulty difficulty;
    private final GomokuAi ai;
    private int turn;
    // 验关只读终局结果，不必在全局凭据锁内等待 AI 运算。获胜后不能重置本局。
    private volatile Outcome outcome = Outcome.PLAYING;

    GomokuMatch(GameDifficulty difficulty, GomokuAi ai) {
        this.ai = ai;
        this.difficulty = difficulty;
    }

    @Override
    public boolean won() {
        return outcome == Outcome.WON;
    }

    @Override
    public synchronized Turn play(String move) {
        if (won() || move == null) {
            return null;
        }
        if ("reset".equals(move)) {
            Arrays.fill(board, 0);
            turn = 0;
            outcome = Outcome.PLAYING;
            return new Turn(-1, outcome, List.of());
        }
        // 携带期望回合号，拒绝同一回合的重复请求和越序落子。
        if (outcome != Outcome.PLAYING || !MOVE.matcher(move).matches()) {
            return null;
        }
        int separator = move.indexOf(':');
        int index = Integer.parseInt(move.substring(separator + 1));
        if (Integer.parseInt(move.substring(0, separator)) != turn
            || index >= SIZE || board[index] != 0) {
            return null;
        }

        board[index] = BLACK;
        List<Integer> line = winningLine(board, index);
        if (!line.isEmpty()) {
            outcome = Outcome.WON;
            return new Turn(-1, outcome, line);
        }
        // 奇数棋盘只可能在黑子落下后满盘，先判胜再判和。
        if (turn * 2 + 1 == SIZE) {
            outcome = Outcome.DRAW;
            return new Turn(-1, outcome, List.of());
        }
        int reply = ai.choose(board, difficulty);
        board[reply] = WHITE;
        turn++;
        line = winningLine(board, reply);
        if (!line.isEmpty()) {
            outcome = Outcome.LOST;
        }
        return new Turn(reply, outcome, line);
    }

    static int offset(int origin, int[] direction, int distance) {
        int row = origin / SIDE + direction[0] * distance;
        int column = origin % SIDE + direction[1] * distance;
        return row < 0 || row >= SIDE || column < 0 || column >= SIDE ? -1 : row * SIDE + column;
    }

    /** 从最后的落点向两端延伸，保留整条连线供前端高亮。 */
    static List<Integer> winningLine(int[] board, int index) {
        int stone = board[index];
        for (int[] direction : DIRECTIONS) {
            int start = index;
            int previous = offset(start, direction, -1);
            while (previous >= 0 && board[previous] == stone) {
                start = previous;
                previous = offset(start, direction, -1);
            }
            var line = new ArrayList<Integer>();
            for (int cell = start; cell >= 0 && board[cell] == stone;
                 cell = offset(cell, direction, 1)) {
                line.add(cell);
            }
            if (line.size() >= TARGET) {
                return line;
            }
        }
        return List.of();
    }
}
