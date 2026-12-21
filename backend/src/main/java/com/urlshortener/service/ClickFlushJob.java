package com.urlshortener.service;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ClickFlushJob {

    private static final Logger log = LoggerFactory.getLogger(ClickFlushJob.class);

    private final ClickCounter clickCounter;

    public ClickFlushJob(ClickCounter clickCounter) {
        this.clickCounter = clickCounter;
    }

    @Scheduled(fixedDelayString = "${app.clicks.flush-interval-ms}",
               initialDelayString = "${app.clicks.flush-interval-ms}")
    public void run() {
        int updated = clickCounter.flush();
        if (updated > 0) {
            log.debug("Flushed click counts for {} links", updated);
        }
    }

    /** Best-effort final flush so a normal shutdown doesn't leave counts sitting in Redis. */
    @PreDestroy
    public void flushOnShutdown() {
        try {
            clickCounter.flush();
        } catch (RuntimeException e) {
            log.warn("Final click flush failed: {}", e.getMessage());
        }
    }
}
