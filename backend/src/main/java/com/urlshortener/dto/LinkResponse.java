package com.urlshortener.dto;

import com.urlshortener.model.Link;
import java.time.Instant;

public record LinkResponse(
        String code,
        String shortUrl,
        String originalUrl,
        Instant createdAt,
        Instant expiresAt,
        long clickCount) {

    public static LinkResponse from(Link link, String baseUrl) {
        return from(link, baseUrl, link.getClickCount());
    }

    public static LinkResponse from(Link link, String baseUrl, long clickCount) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return new LinkResponse(
                link.getCode(),
                base + "/" + link.getCode(),
                link.getOriginalUrl(),
                link.getCreatedAt(),
                link.getExpiresAt(),
                clickCount);
    }
}
