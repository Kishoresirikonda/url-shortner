package com.urlshortener.service;

import com.urlshortener.repository.LinkRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Counts clicks in Redis ("clicks:{code}") and tracks which codes have unflushed counts in
 * the set "clicks:dirty". flush() moves the counts into Postgres in batches.
 *
 * Ordering matters: the counter is incremented BEFORE the code is added to the dirty set,
 * so a concurrent flush can never drop a click (worst case a code is flushed twice, the
 * second time finding nothing to do).
 */
@Component
public class ClickCounter {

    private static final Logger log = LoggerFactory.getLogger(ClickCounter.class);
    static final String KEY_PREFIX = "clicks:";
    static final String DIRTY_SET = "clicks:dirty";
    private static final long BATCH_SIZE = 500;

    private final StringRedisTemplate redis;
    private final LinkRepository repository;

    public ClickCounter(StringRedisTemplate redis, LinkRepository repository) {
        this.redis = redis;
        this.repository = repository;
    }

    /** Records one click; falls back to a direct DB write if Redis is unavailable. */
    public void record(String code) {
        try {
            redis.opsForValue().increment(KEY_PREFIX + code);
            redis.opsForSet().add(DIRTY_SET, code);
        } catch (DataAccessException e) {
            log.warn("Redis unavailable, writing click for '{}' straight to Postgres: {}", code, e.getMessage());
            repository.addClicks(code, 1);
        }
    }

    /** Clicks recorded in Redis but not yet written to Postgres. */
    public long pending(String code) {
        try {
            String raw = redis.opsForValue().get(KEY_PREFIX + code);
            return raw == null ? 0L : Long.parseLong(raw);
        } catch (DataAccessException | NumberFormatException e) {
            return 0L;
        }
    }

    /** Writes buffered counts to Postgres. Returns how many links were updated. */
    public int flush() {
        int flushed = 0;
        try {
            while (true) {
                List<String> codes = redis.opsForSet().pop(DIRTY_SET, BATCH_SIZE);
                if (codes == null || codes.isEmpty()) {
                    return flushed;
                }
                for (int i = 0; i < codes.size(); i++) {
                    String code = codes.get(i);
                    String raw = redis.opsForValue().getAndDelete(KEY_PREFIX + code);
                    if (raw == null) {
                        continue;
                    }
                    long delta;
                    try {
                        delta = Long.parseLong(raw);
                    } catch (NumberFormatException e) {
                        log.error("Discarding corrupt click counter for '{}': {}", code, raw);
                        continue;
                    }
                    try {
                        repository.addClicks(code, delta);
                        flushed++;
                    } catch (RuntimeException e) {
                        log.error("Click flush to Postgres failed for '{}', will retry: {}", code, e.getMessage());
                        // Put back what we took so nothing is lost, then stop until the next run.
                        redis.opsForValue().increment(KEY_PREFIX + code, delta);
                        redis.opsForSet().add(DIRTY_SET, code);
                        List<String> rest = codes.subList(i + 1, codes.size());
                        if (!rest.isEmpty()) {
                            redis.opsForSet().add(DIRTY_SET, rest.toArray(new String[0]));
                        }
                        return flushed;
                    }
                }
            }
        } catch (DataAccessException e) {
            log.warn("Redis unavailable during click flush: {}", e.getMessage());
            return flushed;
        }
    }
}
