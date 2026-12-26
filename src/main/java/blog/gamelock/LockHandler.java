package blog.gamelock;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.HtmlUtils;
import reactor.core.publisher.Mono;
import run.halo.app.theme.ReactivePostContentHandler;

/** 在 Halo 输出文章前核对当前读者的通关凭据，并保留已解锁文章的主题渲染流程。 */
@Component
public class LockHandler implements ReactivePostContentHandler {
    // 使用构建产物的版本号刷新脚本缓存，IDE 直接加载类时可能没有 Manifest。
    private static final String SCRIPT_VERSION = Objects.requireNonNullElse(
        GameLockPlugin.class.getPackage().getImplementationVersion(), "dev");

    private final FullGame game;

    public LockHandler(FullGame game) {
        this.game = game;
    }

    // 同一浏览器可同时解锁多篇文章，每篇文章使用固定且符合 Cookie 命名规则的名称。
    static String cookieName(String key) {
        return "gl-" + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    // 同一 URL 会按读者返回不同内容，不能让代理缓存解锁后的正文。
    private static void privateResponse(ServerWebExchange exchange) {
        if (!exchange.getResponse().isCommitted()) {
            var headers = exchange.getResponse().getHeaders();
            headers.setCacheControl("private, no-store");
            headers.add("Vary", "Cookie");
        }
    }

    @Override
    public Mono<PostContentContext> handle(PostContentContext context) {
        if (context.getPost() == null) {
            return Mono.just(context);
        }
        var rules = LockRules.read(context.getPost());
        if (!rules.enabled()) {
            return Mono.just(context);
        }
        return Mono.deferContextual(view -> {
            ServerWebExchange exchange = view.getOrDefault(LockHandler.class, null);
            if (exchange != null) {
                privateResponse(exchange);
                var cookie = exchange.getRequest().getCookies().getFirst(cookieName(rules.key()));
                if (cookie != null && game.unlocked(rules, cookie.getValue())) {
                    return Mono.just(context);
                }
            }
            // 无请求上下文或验证失败时，同时清除原始内容和渲染后的 HTML。
            String layout = ArticlePreview.layout(context.getContent());
            context.setRaw("");
            context.setContent("<div data-full-lock=\"" + HtmlUtils.htmlEscape(rules.key())
                + "\" data-layout=\"" + layout + "\">全文已锁定，请启用 JavaScript 完成游戏。</div>"
                + "<script type=\"module\" src=\"/plugins/game-lock/assets/play/game-lock.js?v="
                + HtmlUtils.htmlEscape(SCRIPT_VERSION) + "\"></script>");
            return Mono.just(context);
        });
    }
}
