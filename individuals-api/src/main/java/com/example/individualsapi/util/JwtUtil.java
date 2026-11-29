package com.example.individualsapi.util;

import com.example.individualsapi.exception.AccessDeniedException;
import com.example.individualsapi.exception.Services;
import lombok.experimental.UtilityClass;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

@UtilityClass
public class JwtUtil {

    public static Mono<JwtAuthenticationToken> extractToken(ServerWebExchange exchange) {
        return exchange.getPrincipal()
                .filter(principal -> principal instanceof JwtAuthenticationToken)
                .cast(JwtAuthenticationToken.class)
                .switchIfEmpty(Mono.error(new AccessDeniedException(Services.INDIVIDUALS_API, HttpStatus.FORBIDDEN.value())));
    }

    public static Mono<UUID> extractIndividualId(ServerWebExchange exchange) {
        return extractToken(exchange)
                .map(JwtAuthenticationToken::getToken)
                .map(jwt -> jwt.getClaimAsString("individual_id"))
                .map(UUID::fromString);
    }
}
