package com.example.individualsapi.filter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Slf4j
@RequiredArgsConstructor
public class LoggingFilter implements WebFilter {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        log.info("<--- {}, {}{}", exchange.getRequest().getMethod(), exchange.getRequest().getPath(), exchange.getRequest().getQueryParams());
        return chain.filter(exchange)
                .doOnSuccess(_ -> {
                    log.info("--> {}", exchange.getResponse().getStatusCode());
                    MDC.clear();
                });
    }
}
