package com.urlshortener.exception;

public class LinkExpiredException extends RuntimeException {
    public LinkExpiredException(String code) {
        super("Short link has expired: " + code);
    }
}
