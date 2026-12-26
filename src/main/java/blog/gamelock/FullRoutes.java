package blog.gamelock;

import blog.gamelock.game.GameRegistry;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.ReactiveExtensionClient;

/** 全文锁接口负责发题、处理回合和签发 Cookie。正文始终由 Halo 原有的文章页面渲染。 */
@Component
public class FullRoutes {
    private static final String ID_HEADER = "X-Game-Id";
    private static final String MOVES_HEADER = "X-Game-Moves";
    private static final String ROOT = "/game-lock/v2/{key}";

    private final ReactiveExtensionClient client;
    private final FullGame game;
    private final GameRegistry registry;

    public FullRoutes(ReactiveExtensionClient client, FullGame game, GameRegistry registry) {
        this.registry = registry;
        this.client = client;
        this.game = game;
    }

    @Bean
    public RouterFunction<ServerResponse> fullGameRoutes() {
        return RouterFunctions.route()
            .GET("/game-lock/v2/games", request -> noStore().bodyValue(registry.options()))
            .GET(ROOT + "/challenge", this::challenge)
            .GET(ROOT + "/turn", this::turn)
            .GET(ROOT + "/verify", this::verify)
            .build();
    }

    // 发题和验关都读取当前配置，避免撤稿、关锁或修改难度后仍按旧规则发放凭据。
    private Mono<LockRules> currentRules(ServerRequest request) {
        return client.fetch(Post.class, request.pathVariable("key"))
            .filter(Post::isPublished)
            .filter(post -> !post.isDeleted())
            .map(LockRules::read)
            .filter(LockRules::enabled);
    }

    private Mono<ServerResponse> challenge(ServerRequest request) {
        return currentRules(request)
            .flatMap(rules -> Mono.justOrEmpty(game.start(rules)))
            .flatMap(board -> noStore().bodyValue(board))
            .switchIfEmpty(notFound());
    }

    private Mono<ServerResponse> turn(ServerRequest request) {
        String id = request.headers().firstHeader(ID_HEADER);
        String move = request.headers().firstHeader(MOVES_HEADER);
        // 棋局推演是 CPU 计算，避免占用 WebFlux 的 I/O 线程。
        return currentRules(request)
            .flatMap(rules -> Mono.fromCallable(() -> game.play(rules, id, move))
                .subscribeOn(Schedulers.parallel()))
            .flatMap(turn -> noStore().bodyValue(turn))
            .switchIfEmpty(notFound());
    }

    private Mono<ServerResponse> verify(ServerRequest request) {
        String id = request.headers().firstHeader(ID_HEADER);
        String moves = request.headers().firstHeader(MOVES_HEADER);
        boolean secure = "https".equalsIgnoreCase(request.uri().getScheme());
        return currentRules(request)
            .flatMap(rules -> {
                String token = game.verify(rules, id, moves);
                if (token == null) {
                    return Mono.empty();
                }
                var cookie = ResponseCookie.from(LockHandler.cookieName(rules.key()), token)
                    .httpOnly(true)
                    .sameSite("Lax")
                    .path("/")
                    .maxAge(rules.unlockDuration())
                    .secure(secure)
                    .build();
                return noStore()
                    .cookie(cookie)
                    .bodyValue(Map.of("message", rules.successMessage()));
            })
            .switchIfEmpty(notFound());
    }

    // 发题和校验均使用 GET，响应不能被代理缓存或在不同读者之间复用。
    private static ServerResponse.BodyBuilder noStore() {
        return ServerResponse.ok().cacheControl(CacheControl.noStore());
    }

    private static Mono<ServerResponse> notFound() {
        return ServerResponse.notFound().cacheControl(CacheControl.noStore()).build();
    }
}
