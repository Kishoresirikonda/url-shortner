package com.urlshortener.ratelimit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class RateLimitInterceptorTest {

    @Test
    void classifiesRequestsIntoBuckets() {
        assertEquals("create", RateLimitInterceptor.bucketFor("POST", "/api/links"));
        assertEquals("api", RateLimitInterceptor.bucketFor("GET", "/api/links"));
        assertEquals("api", RateLimitInterceptor.bucketFor("GET", "/api/links/abc"));
        assertEquals("api", RateLimitInterceptor.bucketFor("DELETE", "/api/links/abc"));
        assertEquals("redirect", RateLimitInterceptor.bucketFor("GET", "/aB3_x-9"));
        assertEquals("redirect", RateLimitInterceptor.bucketFor("HEAD", "/abc"));
    }

    @Test
    void leavesOtherRequestsUnlimited() {
        assertNull(RateLimitInterceptor.bucketFor("GET", "/actuator/health"));
        assertNull(RateLimitInterceptor.bucketFor("GET", "/v3/api-docs"));
        assertNull(RateLimitInterceptor.bucketFor("GET", "/favicon.ico"));
        assertNull(RateLimitInterceptor.bucketFor("POST", "/abc"));
        assertNull(RateLimitInterceptor.bucketFor("GET", "/ab"));
    }
}
