package blog.gamelock;

import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import run.halo.app.security.AdditionalWebFilter;

/** 将当前请求传给文章渲染链。响应式请求可能切换线程，不能用线程变量传递 Cookie。 */
@Component
public class LockFilter implements AdditionalWebFilter {
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return chain.filter(exchange).contextWrite(context -> context.put(LockHandler.class, exchange));
    }
}
