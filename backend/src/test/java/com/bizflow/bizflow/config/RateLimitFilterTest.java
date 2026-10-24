package com.bizflow.bizflow.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private static final int MAX_REQUESTS = 3;
    private static final long WINDOW_SECONDS = 60;

    private MutableClock clock;
    private RateLimitFilter filter;

    @BeforeEach
    void setUp() {
        clock = new MutableClock();
        filter = new RateLimitFilter(MAX_REQUESTS, WINDOW_SECONDS,
                new RestSecurityErrorHandler(JsonMapper.builder().build()), clock);
    }

    @Test
    void allowsRequestsUpToThreshold_ThenReturns429WithRetryAfter() throws Exception {
        for (int i = 0; i < MAX_REQUESTS; i++) {
            assertThat(send("/api/v1/auth/login", "1.1.1.1").getStatus()).isEqualTo(200);
        }

        clock.advanceSeconds(10);
        MockHttpServletResponse blocked = send("/api/v1/auth/login", "1.1.1.1");

        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isEqualTo("50");
        assertThat(blocked.getContentAsString()).contains("\"code\":429");
    }

    @Test
    void resetsAfterWindowExpires() throws Exception {
        for (int i = 0; i <= MAX_REQUESTS; i++) {
            send("/api/v1/auth/login", "1.1.1.1");
        }

        clock.advanceSeconds(WINDOW_SECONDS);

        assertThat(send("/api/v1/auth/login", "1.1.1.1").getStatus()).isEqualTo(200);
    }

    @Test
    void countsEachClientAndPathSeparately() throws Exception {
        for (int i = 0; i < MAX_REQUESTS; i++) {
            send("/api/v1/auth/login", "1.1.1.1");
        }

        assertThat(send("/api/v1/auth/login", "2.2.2.2").getStatus()).isEqualTo(200);
        assertThat(send("/api/v1/auth/signup", "1.1.1.1").getStatus()).isEqualTo(200);
    }

    @Test
    void doesNotLimitNonAuthEndpoints() throws Exception {
        for (int i = 0; i < MAX_REQUESTS * 3; i++) {
            assertThat(send("/api/v1/equipment", "1.1.1.1").getStatus()).isEqualTo(200);
        }
    }

    private MockHttpServletResponse send(String path, String ip) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    /** Clock the test can move forward to simulate time passing. */
    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-10-24T12:00:00Z");

        void advanceSeconds(long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
