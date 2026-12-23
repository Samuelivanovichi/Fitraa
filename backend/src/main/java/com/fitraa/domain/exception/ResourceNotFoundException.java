package com.fitraa.domain.exception;

public class ResourceNotFoundException extends DomainException {

    public ResourceNotFoundException(String message) {
        super("resource-not-found", message);
    }
}
