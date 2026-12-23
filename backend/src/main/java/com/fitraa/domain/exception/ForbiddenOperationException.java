package com.fitraa.domain.exception;

public class ForbiddenOperationException extends DomainException {

    public ForbiddenOperationException(String message) {
        super("forbidden-operation", message);
    }
}
