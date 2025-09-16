package apiGateway.authentication;
import org.springframework.core.Ordered;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;

@Component
public class AddUserEmailGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // iz Reactive Security Context-a izvuci Authentication
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .map(Authentication::getName) // ovo je username, u tvom slucaju email
                .defaultIfEmpty("") // ako nema auth
                .flatMap(userEmail -> {
                    if (userEmail != null && !userEmail.isEmpty()) {
                        ServerWebExchange mutated = exchange.mutate()
                                .request(r -> r.header("X-User-Email", userEmail))
                                .build();
                        return chain.filter(mutated);
                    } else {
                        return chain.filter(exchange);
                    }
                });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
