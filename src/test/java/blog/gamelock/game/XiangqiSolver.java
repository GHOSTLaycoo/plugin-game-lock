package blog.gamelock.game;

import java.util.ArrayList;
import java.util.List;

/** 离线枚举连将杀。红方每手必须将军，黑方可以任选合法应将手段。 */
final class XiangqiSolver {
    private final char[] board;
    private int nodes;

    XiangqiSolver(String position) {
        board = position.toCharArray();
    }

    private int king(boolean red) {
        for (int i = red ? 66 : 3; i < board.length; i++) {
            if (board[i] == (red ? 'K' : 'k')) return i;
        }
        throw new IllegalArgumentException("缺少将帅");
    }

    boolean checked(boolean red) {
        int target = king(red);
        for (int i = 0; i < board.length; i++) {
            if (board[i] != '.' && Character.isUpperCase(board[i]) != red && reaches(i, target)) {
                return true;
            }
        }
        return false;
    }

    boolean reaches(int from, int to) {
        int x = to % 9, y = to / 9;
        int dx = x - from % 9, dy = y - from / 9;
        int ax = Math.abs(dx), ay = Math.abs(dy);
        boolean red = Character.isUpperCase(board[from]);
        boolean palace = x >= 3 && x <= 5 && (red ? y >= 7 : y <= 2);
        return switch (Character.toUpperCase(board[from])) {
            case 'K' -> palace && ax + ay == 1
                || dx == 0 && board[to] == (red ? 'k' : 'K') && screens(from, to) == 0;
            case 'A' -> palace && ax == 1 && ay == 1;
            case 'B' -> ax == 2 && ay == 2 && (y >= 5) == red && board[(from + to) / 2] == '.';
            case 'N' -> ax * ay == 2 && board[from + dx / 2 + 9 * (dy / 2)] == '.';
            case 'R', 'C' -> (ax == 0 ^ ay == 0) && screens(from, to)
                == (Character.toUpperCase(board[from]) == 'C' && board[to] != '.' ? 1 : 0);
            case 'P' -> dx == 0 && dy == (red ? -1 : 1)
                || ax == 1 && dy == 0 && (y < 5) == red;
            default -> false;
        };
    }

    private int screens(int from, int to) {
        int step = Integer.signum(to - from) * (from % 9 == to % 9 ? 9 : 1);
        int count = 0;
        for (int i = from + step; i != to; i += step) {
            if (board[i] != '.') count++;
        }
        return count;
    }

    char apply(int move) {
        char captured = board[move % 100];
        board[move % 100] = board[move / 100];
        board[move / 100] = '.';
        return captured;
    }

    private void undo(int move, char captured) {
        board[move / 100] = board[move % 100];
        board[move % 100] = captured;
    }

    List<Integer> moves(boolean red) {
        var result = new ArrayList<Integer>();
        for (int from = 0; from < board.length; from++) {
            if (board[from] == '.' || Character.isUpperCase(board[from]) != red) continue;
            for (int to = 0; to < board.length; to++) {
                if (board[to] != '.' && Character.isUpperCase(board[to]) == red) continue;
                if (!reaches(from, to)) continue;
                int move = from * 100 + to;
                char captured = apply(move);
                if (!checked(red) && (!red || checked(false))) result.add(move);
                undo(move, captured);
            }
        }
        return result;
    }

    // 每一步只收录唯一能强制取胜的局面，电脑选可拖延最久的防守。
    String line(int depth) {
        StringBuilder steps = new StringBuilder();
        for (int left = depth; left > 0; left--) {
            var checks = moves(true);
            int best = -1;
            for (int move : checks) {
                char captured = apply(move);
                boolean wins = forced(left - 1);
                undo(move, captured);
                if (!wins) continue;
                if (best >= 0) return null;
                best = move;
            }
            if (best < 0) return null;
            apply(best);
            int reply = -1;
            for (int defense : moves(false)) {
                char captured = apply(defense);
                boolean shorter = canWin(left - 2);
                undo(defense, captured);
                if (!shorter) {
                    reply = defense;
                    break;
                }
            }
            if ((left == 1) != (reply == -1)) return null;
            if (reply >= 0) apply(reply);
            steps.append(' ').append(best).append(',').append(reply);
            for (int move : checks) {
                if (move != best) steps.append(',').append(move);
            }
        }
        return steps.toString();
    }

    private boolean forced(int remaining) {
        for (int defense : moves(false)) {
            char captured = apply(defense);
            boolean win = canWin(remaining);
            undo(defense, captured);
            if (!win) return false;
        }
        return true;
    }

    boolean canWin(int remaining) {
        if (remaining <= 0) return false;
        if (++nodes > 20000) throw new IllegalStateException("超出离线搜索预算");
        for (int move : moves(true)) {
            char captured = apply(move);
            boolean win = forced(remaining - 1);
            undo(move, captured);
            if (win) return true;
        }
        return false;
    }
}
