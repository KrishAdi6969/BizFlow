package com.bizflow.bizflow.config;

import com.bizflow.bizflow.service.GoogleIdTokenVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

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
     * The decoder stays private to the verifier: as a {@link JwtDecoder} bean it would be picked up by a future
     * {@code oauth2ResourceServer()} and Google ID tokens would then pass as API bearer tokens.
     */
    @Bean
    public GoogleIdTokenVerifier googleIdTokenVerifier(@Value("${app.google.client-ids:}") List<String> clientIds) {
        return new GoogleIdTokenVerifier(googleIdTokenDecoder(GOOGLE_JWK_SET_URI, null, null), clientIds);
    }

    static JwtDecoder googleIdTokenDecoder(String jwkSetUri, Duration connectTimeout, Duration readTimeout) {
        return NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
    }
}
