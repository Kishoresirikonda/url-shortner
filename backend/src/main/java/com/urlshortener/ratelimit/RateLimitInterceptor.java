package com.urlshortener.ratelimit;

import com.urlshortener.exception.RateLimitExceededException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * An interceptor (not a servlet filter) so CORS headers are already on the response when a
 * 429 is returned; otherwise the browser would hide the error from the frontend.
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    static final Duration WINDOW = Duration.ofMinutes(1);

    private final RateLimiter limiter;
    private final boolean enabled;
    private final int createLimit;
    private final int redirectLimit;
    private final int apiLimit;

    public RateLimitInterceptor(RateLimiter limiter,
                                @Value("${app.rate-limit.enabled}") boolean enabled,
                                @Value("${app.rate-limit.create-per-minute}") int createLimit,
                                @Value("${app.rate-limit.redirect-per-minute}") int redirectLimit,
                                @Value("${app.rate-limit.api-per-minute}") int apiLimit) {
        this.limiter = limiter;
        this.enabled = enabled;
        this.createLimit = createLimit;
        this.redirectLimit = redirectLimit;
        this.apiLimit = apiLimit;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!enabled) {
            return true;
        }
        String bucket = bucketFor(request.getMethod(), request.getRequestURI());
        if (bucket == null) {
            return true;
        }
        if (!limiter.tryAcquire(bucket, request.getRemoteAddr(), limitFor(bucket), WINDOW)) {
            throw new RateLimitExceededException(WINDOW.toSeconds());
        }
        return true;
    }

    private int limitFor(String bucket) {
        return switch (bucket) {
            case "create" -> createLimit;
            case "redirect" -> redirectLimit;
            default -> apiLimit;
        };
    }

    /** Which limit applies to a request, or null if it is not rate limited. */
    static String bucketFor(String method, String path) {
        if ("POST".equals(method) && "/api/links".equals(path)) {
            return "create";
        }
        if (path.startsWith("/api/")) {
            return "api";
        }
        if (("GET".equals(method) || "HEAD".equals(method)) && path.matches("^/[A-Za-z0-9_-]{3,32}$")) {
            return "redirect";
        }
        return null;
    }
}
