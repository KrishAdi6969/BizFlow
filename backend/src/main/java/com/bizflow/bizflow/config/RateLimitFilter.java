package com.bizflow.bizflow.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed-window rate limiter for the public auth endpoints, keyed by client IP and path.
 * Requests over {@code app.rate-limit.auth.max-requests} within {@code app.rate-limit.auth.window-seconds}
 * receive 429 with a {@code Retry-After} header.
 * <p>
 * State is in memory, so each app instance counts separately.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private static final long MILLIS_PER_SECOND = 1_000;

    static final String AUTH_PATH_PREFIX = "/api/v1/auth/";
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(long startMillis, AtomicInteger count) {
        boolean expired(long now, long duration) {
            return now - startMillis >= duration;
        }
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final int maxRequests;
    private final long windowMillis;
    private final RestSecurityErrorHandler errorWriter;
    private final Clock clock;

    @Autowired
    public RateLimitFilter(@Value("${app.rate-limit.auth.max-requests:10}") int maxRequests,
                           @Value("${app.rate-limit.auth.window-seconds:60}") long windowSeconds,
                           RestSecurityErrorHandler errorWriter) {
        this(maxRequests, windowSeconds, errorWriter, Clock.systemUTC());
    }

    RateLimitFilter(int maxRequests, long windowSeconds, RestSecurityErrorHandler errorWriter, Clock clock) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowSeconds * MILLIS_PER_SECOND;
        this.errorWriter = errorWriter;
        this.clock = clock;
    }

    /** Only auth endpoints are limited; everything else passes straight through. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(AUTH_PATH_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain)
            throws ServletException, IOException {
        long now = clock.millis();
        evictExpiredWindows(now);

        String key = request.getRemoteAddr() + "|" + request.getRequestURI();
        Window window = windows.compute(key, (ignored, current) -> liveWindow(current, now));

        if (window.count().incrementAndGet() > maxRequests) {
            long remainingMillis = window.startMillis() + windowMillis - now;
            long roundedUp = (remainingMillis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND;
            long retryAfterSeconds = Math.max(1, roundedUp);
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
            errorWriter.write(response, HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please try again later.");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private Window liveWindow(Window window, long now) {
        if (window == null || window.expired(now, windowMillis)) {
            return new Window(now, new AtomicInteger());
        }
        return window;
    }

    // Keeps memory bounded when many distinct clients hit the endpoints.
    private void evictExpiredWindows(long now) {
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> window.expired(now, windowMillis));
        }
    }
}
