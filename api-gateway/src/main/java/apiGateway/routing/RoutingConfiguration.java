package apiGateway.routing;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RoutingConfiguration {

    @Bean
    RouteLocator gatewayRouting(RouteLocatorBuilder builder) {
        return builder.routes()

                // currency exchange
                .route(p -> p.path("/currency-exchange", "/currency-exchange/**")
                        .uri("lb://currency-exchange"))

                // currency conversion (feign endpoint)
                .route(p -> p.path("/currency-conversion-feign", "/currency-conversion-feign/**")
                        .uri("lb://currency-conversion"))
                // rewrite plain /currency-conversion -> /currency-conversion-feign 
                .route(p -> p.path("/currency-conversion", "/currency-conversion/**")
                        .filters(f -> f.rewritePath("^/currency-conversion(?<remaining>/?.*)$",
                                                     "/currency-conversion-feign${remaining}"))
                        .uri("lb://currency-conversion"))

                // users service
                .route(p -> p.path("/users", "/users/**")
                        .uri("lb://users-service"))

                // bank account
                .route(p -> p.path("/bank-accounts", "/bank-accounts/**")
                        .uri("lb://bank-accounts"))
                .route(p -> p.path("/bank-accounts/user", "/bank-accounts/user/**")
                        .uri("lb://bank-accounts"))

                // crypto wallet
                .route(p -> p.path("/crypto-wallet", "/crypto-wallet/**")
                        .uri("lb://crypto-wallet"))
                .route(p -> p.path("/crypto-wallet/user", "/crypto-wallet/user/**")
                        .uri("lb://crypto-wallet"))

                // crypto exchange
                .route(p -> p.path("/crypto-exchange", "/crypto-exchange/**")
                        .uri("lb://crypto-exchange"))

                // crypto conversion 
                .route(p -> p.path("/crypto-conversion-feign", "/crypto-conversion-feign/**")
                        .uri("lb://crypto-conversion"))
                // rewrite /crypto-conversion -> /crypto-conversion-feign
                .route(p -> p.path("/crypto-conversion", "/crypto-conversion/**")
                        .filters(f -> f.rewritePath("^/crypto-conversion(?<remaining>/?.*)$",
                                                     "/crypto-conversion-feign${remaining}"))
                        .uri("lb://crypto-conversion"))

                // trade service
                .route(p -> p.path("/trade-service", "/trade-service/**")
                        .uri("lb://trade-service"))

                .build();
    }
}
