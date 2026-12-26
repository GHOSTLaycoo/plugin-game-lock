package blog.gamelock.game;

import java.util.List;

/** 每局独立的交互状态。回合请求只提交玩家操作，电脑落子和胜负由服务器决定。 */
public interface TurnGame {
    enum Outcome { PLAYING, WON, LOST, DRAW }

    /** reply 为走法编码，无需回子时为 -1。line 表示五子棋连线或象棋下一步可选走法。 */
    record Turn(int reply, Outcome outcome, List<Integer> line) {
    }

    /** 非法操作或过期回合返回 null，不改变盘面。 */
    Turn play(String move);

    boolean won();
}
