package com.fitraa.domain.exception;

import java.net.URI;

public abstract class DomainException extends RuntimeException {

    private final String errorCode;
    private final URI typeUri;

    protected DomainException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.typeUri = URI.create("https://fitraa.app/errors/" + errorCode);
    }

    public String getErrorCode() {
        return errorCode;
    }

    public URI getTypeUri() {
        return typeUri;
    }
}
