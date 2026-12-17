package com.pinpoint.services;

import org.springframework.http.HttpStatus;

public class OperationException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final HttpStatus status;

    public OperationException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() { return status; }
}
