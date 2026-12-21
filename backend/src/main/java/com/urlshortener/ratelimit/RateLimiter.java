package com.urlshortener.ratelimit;

import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/** Fixed-window counter per (bucket, client) in Redis. Fails open if Redis is unavailable. */
@Component
public class RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);

    // INCR + EXPIRE in one atomic step; also repairs a key that somehow lost its TTL.
    private static final RedisScript<Long> COUNT_SCRIPT = new DefaultRedisScript<>("""
            local c = redis.call('INCR', KEYS[1])
            if c == 1 or redis.call('PTTL', KEYS[1]) < 0 then
              redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            return c
            """, Long.class);

    private final StringRedisTemplate redis;

    public RateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Returns true if the request is within the limit. */
    public boolean tryAcquire(String bucket, String clientId, int limit, Duration window) {
        try {
            Long count = redis.execute(COUNT_SCRIPT, List.of("rl:" + bucket + ":" + clientId),
                    String.valueOf(window.toMillis()));
            return count == null || count <= limit;
        } catch (DataAccessException e) {
            log.warn("Redis unavailable, skipping rate limit for '{}': {}", bucket, e.getMessage());
            return true;
        }
    }
}
