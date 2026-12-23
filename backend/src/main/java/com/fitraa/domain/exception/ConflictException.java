package com.fitraa.domain.exception;

public class ConflictException extends DomainException {

    public ConflictException(String message) {
        super("resource-conflict", message);
    }
}
