package com.gatewayServer;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Configuration
public class CustomRouteLocator {

    @Bean
    public RouteLocator commerceFlowRouteConfig(RouteLocatorBuilder routeLocatorBuilder) {
        return routeLocatorBuilder.routes()
                .route(predicateSpec -> predicateSpec.path("/commerceflow/customer/**")
                        .filters(gatewayFilterSpec -> gatewayFilterSpec.rewritePath("/commerceflow/customer/(?<segment>.*)", "/${segment}")
                                .circuitBreaker(config -> config.setName("customerCircuitBreaker")
                                        .setFallbackUri("forward:/contact-support"))
                                .retry(retryConfig -> retryConfig
                                        .setRetries(3)
                                        .setMethods(HttpMethod.GET,HttpMethod.POST)
                                        .setBackoff(Duration.ofMillis(100),Duration.ofMillis(1000),3,true))
                        )
                        .uri("lb://CUSTOMER"))
                .route(predicateSpec -> predicateSpec.path("/commerceflow/payment/**")
                        .filters(gatewayFilterSpec -> gatewayFilterSpec.rewritePath("/commerceflow/payment/(?<segment>.*)", "/${segment}")
                                .circuitBreaker(config -> config.setName("paymentCircuitBreaker")
                                        .setFallbackUri("forward:/contact-support"))
                                .requestRateLimiter(config -> config
                                        .setKeyResolver(keyResolver())
                                        .setRateLimiter(redisRateLimiter()))
                                )
                        .uri("lb://PAYMENT"))
                .route(predicateSpec -> predicateSpec.path("/commerceflow/order/**")
                        .filters(gatewayFilterSpec -> gatewayFilterSpec.rewritePath("/commerceflow/order/(?<segment>.*)", "/${segment}")
                                .circuitBreaker(config -> config.setName("orderCircuitBreaker")
                                        .setFallbackUri("forward:/contact-support"))
                                .requestRateLimiter(config -> config
                                        .setKeyResolver(keyResolver())
                                        .setRateLimiter(redisRateLimiter()))
                               )
                        .uri("lb://ORDER"))
                .route(predicateSpec -> predicateSpec.path("/commerceflow/notification/**")
                        .filters(gatewayFilterSpec -> gatewayFilterSpec.rewritePath("/commerceflow/notification/(?<segment>.*)", "/${segment}"))
                        .uri("lb://NOTIFICATION"))
                .route(predicateSpec -> predicateSpec.path("/commerceflow/catalog/**")
                        .filters(gatewayFilterSpec -> gatewayFilterSpec.rewritePath("/commerceflow/catalog/(?<segment>.*)", "/${segment}")
                                .circuitBreaker(config -> config.setName("catalogCircuitBreaker")
                                        .setFallbackUri("forward:/contact-support"))
                                .retry(retryConfig -> retryConfig
                                        .setRetries(3)
                                        .setMethods(HttpMethod.POST,HttpMethod.GET,HttpMethod.PUT,HttpMethod.DELETE)
                                        .setBackoff(Duration.ofMillis(100), Duration.ofMillis(1000), 3, true))
                                .requestRateLimiter(config -> config
                                        .setKeyResolver(keyResolver())
                                        .setRateLimiter(redisRateLimiter()))
                        )
                        .uri("lb://CATALOG"))
                .route(predicateSpec -> predicateSpec.path("/commerceflow/inventory/**")
                        .filters(gatewayFilterSpec -> gatewayFilterSpec.rewritePath("/commerceflow/inventory/(?<segment>.*)", "/${segment}")
                                .circuitBreaker(config -> config.setName("inventoryCircuitBreaker")
                                        .setFallbackUri("forward:/contact-support"))
                                .retry(retryConfig -> retryConfig
                                        .setRetries(3)
                                        .setMethods(HttpMethod.GET,HttpMethod.POST)
                                        .setBackoff(Duration.ofMillis(100),Duration.ofMillis(1000),3,true))
                                .requestRateLimiter(config -> config
                                        .setKeyResolver(keyResolver())
                                        .setRateLimiter(redisRateLimiter()))
                        )
                        .uri("lb://INVENTORY"))
                .route(predicateSpec -> predicateSpec.path("/commerceflow/shipment/**")
                        .filters(gatewayFilterSpec -> gatewayFilterSpec.rewritePath("/commerceflow/shipment/(?<segment>.*)", "/${segment}")
                                .circuitBreaker(config -> config.setName("shipmentCircuitBreaker")
                                        .setFallbackUri("forward:/contact-support"))
                                .requestRateLimiter(config -> config
                                        .setKeyResolver(keyResolver())
                                        .setRateLimiter(redisRateLimiter()))
                        )
                        .uri("lb://SHIPMENT"))
                .route(predicateSpec -> predicateSpec.path("/commerceflow/cart/**")
                        .filters(gatewayFilterSpec -> gatewayFilterSpec.rewritePath("/commerceflow/cart/(?<segment>.*)", "/${segment}")
                                .circuitBreaker(config -> config.setName("cartCircuitBreaker")
                                        .setFallbackUri("forward:/contact-support"))
                                .requestRateLimiter(config -> config
                                        .setKeyResolver(keyResolver())
                                        .setRateLimiter(redisRateLimiter()))
                        )
                        .uri("lb://CART"))

                .build();
    }

    @Bean
    public RedisRateLimiter redisRateLimiter(){
        return new RedisRateLimiter(3,3,1);
    }

    @Bean
    public KeyResolver keyResolver(){
        return exchange -> Mono.justOrEmpty(exchange.getRequest().getHeaders().getFirst("user")).defaultIfEmpty("anonymous");
    }
}
