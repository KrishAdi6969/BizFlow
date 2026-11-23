package com.bizflow.bizflow.config;

import com.bizflow.bizflow.service.GoogleIdTokenVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.List;

/**
 * Google sign-in for the mobile app: the app gets an ID token from Google and the backend checks it.
 * Google's signing keys are fetched lazily (on the first sign-in) and cached, so start-up needs no network.
 */
@Configuration
public class GoogleAuthConfig {

    static final String GOOGLE_JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";

    /**
     * {@code app.google.client-ids}: comma-separated web/iOS/Android client IDs; empty turns Google sign-in off.
     * {@code app.google.jwks-connect-timeout-ms} / {@code app.google.jwks-read-timeout-ms} bound the download of
     * Google's signing keys so a slow Google cannot tie up request threads.
     * The decoder stays private to the verifier: as a {@link JwtDecoder} bean it would be picked up by a future
     * {@code oauth2ResourceServer()} and Google ID tokens would then pass as API bearer tokens.
     */
    @Bean
    public GoogleIdTokenVerifier googleIdTokenVerifier(
            @Value("${app.google.client-ids:}") List<String> clientIds,
            @Value("${app.google.jwks-connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${app.google.jwks-read-timeout-ms:5000}") long readTimeoutMs) {
        JwtDecoder decoder = googleIdTokenDecoder(GOOGLE_JWK_SET_URI,
                Duration.ofMillis(connectTimeoutMs), Duration.ofMillis(readTimeoutMs));
        return new GoogleIdTokenVerifier(decoder, clientIds);
    }

    static JwtDecoder googleIdTokenDecoder(String jwkSetUri, Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);
        return NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .restOperations(new RestTemplate(requestFactory))
                .build();
    }
}
