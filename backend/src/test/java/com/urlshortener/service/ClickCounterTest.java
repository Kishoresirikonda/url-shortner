package com.urlshortener.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.urlshortener.repository.LinkRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class ClickCounterTest {

    @Mock StringRedisTemplate redis;
    @Mock ValueOperations<String, String> valueOps;
    @Mock SetOperations<String, String> setOps;
    @Mock LinkRepository repository;

    ClickCounter counter;

    @BeforeEach
    void setUp() {
        lenient().when(redis.opsForValue()).thenReturn(valueOps);
        lenient().when(redis.opsForSet()).thenReturn(setOps);
        counter = new ClickCounter(redis, repository);
    }

    @Test
    void recordIncrementsCounterAndMarksCodeDirty() {
        counter.record("abc");

        verify(valueOps).increment("clicks:abc");
        verify(setOps).add("clicks:dirty", "abc");
        verify(repository, never()).addClicks("abc", 1L);
    }

    @Test
    void recordFallsBackToDatabaseWhenRedisIsDown() {
        when(valueOps.increment("clicks:abc")).thenThrow(new RedisConnectionFailureException("down"));

        counter.record("abc");

        verify(repository).addClicks("abc", 1L);
    }

    @Test
    void flushWritesBufferedCountsToDatabase() {
        when(setOps.pop("clicks:dirty", 500L)).thenReturn(List.of("abc"), List.of());
        when(valueOps.getAndDelete("clicks:abc")).thenReturn("5");

        assertEquals(1, counter.flush());

        verify(repository).addClicks("abc", 5L);
    }

    @Test
    void flushRestoresCountsAndRequeuesWhenDatabaseFails() {
        when(setOps.pop("clicks:dirty", 500L)).thenReturn(List.of("abc", "def"));
        when(valueOps.getAndDelete("clicks:abc")).thenReturn("5");
        when(repository.addClicks("abc", 5L)).thenThrow(new RuntimeException("db down"));

        assertEquals(0, counter.flush());

        verify(valueOps).increment("clicks:abc", 5L);
        verify(setOps).add("clicks:dirty", "abc");
        verify(setOps).add("clicks:dirty", "def");
        verify(valueOps, never()).getAndDelete("clicks:def");
    }

    @Test
    void pendingReadsBufferedCount() {
        when(valueOps.get("clicks:abc")).thenReturn("7");
        when(valueOps.get("clicks:none")).thenReturn(null);

        assertEquals(7L, counter.pending("abc"));
        assertEquals(0L, counter.pending("none"));
    }
}
