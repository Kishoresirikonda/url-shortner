package com.urlshortener.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urlshortener.service.LinkCache.CachedLink;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class LinkCacheTest {

    @Test
    void roundTripsUrlWithoutExpiry() {
        CachedLink decoded = LinkCache.decode(LinkCache.encode("https://example.com/a", null));
        assertEquals("https://example.com/a", decoded.url());
        assertNull(decoded.expiresAt());
        assertFalse(decoded.isNotFound());
        assertFalse(decoded.isExpired());
    }

    @Test
    void roundTripsExpiryAtMillisecondPrecision() {
        Instant expiry = Instant.ofEpochMilli(4_102_444_800_000L);
        CachedLink decoded = LinkCache.decode(LinkCache.encode("https://example.com", expiry));
        assertEquals(expiry, decoded.expiresAt());
        assertFalse(decoded.isExpired());
    }

    @Test
    void urlMayContainPipeCharacters() {
        CachedLink decoded = LinkCache.decode(LinkCache.encode("https://example.com/?a=1|2", null));
        assertEquals("https://example.com/?a=1|2", decoded.url());
    }

    @Test
    void detectsExpiredEntries() {
        CachedLink decoded = LinkCache.decode(LinkCache.encode("https://example.com", Instant.now().minusSeconds(5)));
        assertTrue(decoded.isExpired());
    }

    @Test
    void notFoundMarkerDecodes() {
        assertTrue(LinkCache.decode("NF").isNotFound());
    }

    @Test
    void malformedValuesReturnNull() {
        assertNull(LinkCache.decode(""));
        assertNull(LinkCache.decode("no-separator"));
        assertNull(LinkCache.decode("|https://example.com"));
        assertNull(LinkCache.decode("abc|https://example.com"));
        assertNull(LinkCache.decode("123|"));
    }
}
