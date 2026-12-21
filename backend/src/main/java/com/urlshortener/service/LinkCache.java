package com.urlshortener.service;

import com.urlshortener.model.Link;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Cache-aside store for redirect lookups: key "url:{code}".
 * Value is "{expiresAtEpochMs or 0}|{url}", or "NF" for a remembered miss.
 * Every Redis failure degrades to a cache miss, so Redis being down never breaks redirects.
 */
@Component
public class LinkCache {

    private static final Logger log = LoggerFactory.getLogger(LinkCache.class);
    private static final String KEY_PREFIX = "url:";
    private static final String NOT_FOUND = "NF";

    /** A cache entry. url == null means "this code is known not to exist". */
    public record CachedLink(String url, Instant expiresAt) {
        public boolean isNotFound() {
            return url == null;
        }

        public boolean isExpired() {
            return expiresAt != null && !expiresAt.isAfter(Instant.now());
        }
    }

    private final StringRedisTemplate redis;
    private final Duration ttl;
    private final Duration notFoundTtl;

    public LinkCache(StringRedisTemplate redis,
                     @Value("${app.cache.ttl}") Duration ttl,
                     @Value("${app.cache.not-found-ttl}") Duration notFoundTtl) {
        this.redis = redis;
        this.ttl = ttl;
        this.notFoundTtl = notFoundTtl;
    }

    public Optional<CachedLink> get(String code) {
        try {
            String raw = redis.opsForValue().get(KEY_PREFIX + code);
            if (raw == null) {
                return Optional.empty();
            }
            CachedLink parsed = decode(raw);
            if (parsed == null) {
                evict(code); // corrupt entry; treat as a miss
                return Optional.empty();
            }
            return Optional.of(parsed);
        } catch (DataAccessException e) {
            log.warn("Redis unavailable on cache read for '{}': {}", code, e.getMessage());
            return Optional.empty();
        }
    }

    public void put(Link link) {
        Duration effective = ttl;
        if (link.getExpiresAt() != null) {
            Duration remaining = Duration.between(Instant.now(), link.getExpiresAt());
            if (remaining.isZero() || remaining.isNegative()) {
                return; // already expired, nothing worth caching
            }
            if (remaining.compareTo(effective) < 0) {
                effective = remaining;
            }
        }
        write(link.getCode(), encode(link.getOriginalUrl(), link.getExpiresAt()), effective);
    }

    public void putNotFound(String code) {
        write(code, NOT_FOUND, notFoundTtl);
    }

    public void evict(String code) {
        try {
            redis.delete(KEY_PREFIX + code);
        } catch (DataAccessException e) {
            log.warn("Redis unavailable on cache evict for '{}': {}", code, e.getMessage());
        }
    }

    private void write(String code, String value, Duration duration) {
        try {
            redis.opsForValue().set(KEY_PREFIX + code, value, duration);
        } catch (DataAccessException e) {
            log.warn("Redis unavailable on cache write for '{}': {}", code, e.getMessage());
        }
    }

    static String encode(String url, Instant expiresAt) {
        long millis = expiresAt == null ? 0L : expiresAt.toEpochMilli();
        return millis + "|" + url;
    }

    /** Returns null if the raw value is malformed. */
    static CachedLink decode(String raw) {
        if (NOT_FOUND.equals(raw)) {
            return new CachedLink(null, null);
        }
        int sep = raw.indexOf('|');
        if (sep < 1 || sep == raw.length() - 1) {
            return null;
        }
        try {
            long millis = Long.parseLong(raw.substring(0, sep));
            Instant expiresAt = millis == 0L ? null : Instant.ofEpochMilli(millis);
            return new CachedLink(raw.substring(sep + 1), expiresAt);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
