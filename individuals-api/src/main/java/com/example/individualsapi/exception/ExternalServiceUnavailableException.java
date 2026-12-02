package com.example.individualsapi.exception;

public class ExternalServiceUnavailableException extends RuntimeException {

    public ExternalServiceUnavailableException(Services service) {
        super("Service %s unavailable".formatted(service.getServiceName()));
    }
}
