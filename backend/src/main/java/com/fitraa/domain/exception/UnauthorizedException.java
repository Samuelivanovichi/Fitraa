package com.fitraa.domain.exception;

public class UnauthorizedException extends DomainException {

    public UnauthorizedException(String message) {
        super("unauthorized", message);
    }
}
