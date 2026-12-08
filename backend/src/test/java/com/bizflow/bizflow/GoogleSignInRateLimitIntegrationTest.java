package com.bizflow.bizflow;

import com.bizflow.bizflow.integration.google.GoogleIdTokenVerifier;
import com.bizflow.bizflow.support.GoogleTestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Default rate limit (10 per 60 s per IP and path); fresh context so the counters start at zero. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class GoogleSignInRateLimitIntegrationTest {

    @TestConfiguration
    static class FakeGoogle {
        @Bean
        @Primary
        GoogleIdTokenVerifier qaGoogleIdTokenVerifier() {
            return GoogleTestTokens.verifier();
        }
    }

    @Autowired MockMvc mvc;

    @Test
    void googleLogin_Should_Return429OnEleventhRequest_When_SameIpExceedsDefaultLimit() throws Exception {
        for (int i = 1; i <= 10; i++) {
            mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"idToken\":\"garbage\"}").with(r -> { r.setRemoteAddr("10.9.8.7"); return r; }))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"garbage\"}").with(r -> { r.setRemoteAddr("10.9.8.7"); return r; }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value(429));
        mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"garbage\"}").with(r -> { r.setRemoteAddr("10.9.8.99"); return r; }))
                .andExpect(status().isUnauthorized());
    }
}
