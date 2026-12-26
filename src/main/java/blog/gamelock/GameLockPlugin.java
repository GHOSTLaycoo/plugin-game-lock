package blog.gamelock;

import org.springframework.stereotype.Component;
import run.halo.app.plugin.BasePlugin;
import run.halo.app.plugin.PluginContext;

/** Halo 插件入口，具体路由和文章处理器由插件容器管理。 */
@Component
public class GameLockPlugin extends BasePlugin {
    public GameLockPlugin(PluginContext context) {
        super(context);
    }
}
