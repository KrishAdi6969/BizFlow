package com.bizflow.bizflow.config;

import com.bizflow.bizflow.service.GoogleIdTokenVerifier;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.util.List;

/**
 * Google sign-in for the mobile app: the app gets an ID token from Google and the backend checks it.
 * Google's signing keys are fetched lazily (on the first sign-in) and cached, so start-up needs no network.
 */
@Configuration
public class GoogleAuthConfig {

    public static final String GOOGLE_ID_TOKEN_DECODER = "googleIdTokenDecoder";
    static final String GOOGLE_JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";

    @Bean(GOOGLE_ID_TOKEN_DECODER)
    public JwtDecoder googleIdTokenDecoder() {
        return NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWK_SET_URI).build();
    }

    /** {@code app.google.client-ids}: comma-separated web/iOS/Android client IDs; empty turns Google sign-in off. */
    @Bean
    public GoogleIdTokenVerifier googleIdTokenVerifier(@Qualifier(GOOGLE_ID_TOKEN_DECODER) JwtDecoder googleIdTokenDecoder,
                                                       @Value("${app.google.client-ids:}") List<String> clientIds) {
        return new GoogleIdTokenVerifier(googleIdTokenDecoder, clientIds);
    }
}
