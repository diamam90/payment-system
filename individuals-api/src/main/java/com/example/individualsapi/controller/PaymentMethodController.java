package com.example.individualsapi.controller;

import com.example.individuals.api.PaymentServiceApi;
import com.example.individuals.dto.PaymentMethodResponse;
import com.example.individualsapi.mapper.PaymentMethodMapper;
import com.example.individualsapi.service.PaymentService;
import com.example.payment.dto.PaymentMethodFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequiredArgsConstructor
public class PaymentMethodController implements PaymentServiceApi {

    private final PaymentService paymentService;
    private final PaymentMethodMapper paymentMethodMapper;

    @Override
    public Mono<ResponseEntity<Flux<PaymentMethodResponse>>> getPaymentMethods(String currencyCode, @Nullable String countryCode, @Nullable String type, ServerWebExchange exchange) {
        PaymentMethodFilter filter = new PaymentMethodFilter();
        if (countryCode != null) filter.setCountryCode(countryCode);
        if (type != null) filter.setType(PaymentMethodFilter.TypeEnum.fromValue(type));

        return Mono.just(ResponseEntity.ok(paymentService.getMethods(filter)
                .map(paymentMethodMapper::toResponse)));
    }
}