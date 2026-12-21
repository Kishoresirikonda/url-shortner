package com.urlshortener.exception;

public class AliasTakenException extends RuntimeException {
    public AliasTakenException(String code) {
        super("Alias is not available: " + code);
    }
}
