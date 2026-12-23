package com.fitraa.domain.exception;

public class BadRequestException extends DomainException {

    public BadRequestException(String errorCode, String message) {
        super(errorCode, message);
    }
}
