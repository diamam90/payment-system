package com.example.individualsapi.exception;

import lombok.Getter;

@Getter
public class ObjectNotFoundException extends RuntimeException {

    private final Services service;
    private final String error;

    public ObjectNotFoundException(Services service, String message) {
        this.error = message;
        this.service = service;
    }
}
