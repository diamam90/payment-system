package com.example.individualsapi.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Services {

    INDIVIDUALS_API("Individuals-Api"),
    PERSON_SERVICE("Person-service"),
    TRANSACTION_SERVICE("Transaction-service"),
    KEYCLOAK("Keycloak"),
    CURRENCY_RATE_SERVICE("Currency-rate-service"),
    PAYMENT_SERVICE("Payment-service")
    ;

    private final String serviceName;
}
