package com.bizflow.bizflow.config;

import com.bizflow.bizflow.service.GoogleIdTokenVerifier;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.assertj.core.api.Assertions.assertThat;

/** Loads only {@link GoogleAuthConfig}: no database, no network. */
class GoogleAuthConfigTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(GoogleAuthConfig.class)
            .withPropertyValues("app.google.client-ids=web-client.apps.googleusercontent.com");

    // A JwtDecoder bean would be picked up by a future oauth2ResourceServer() and accept Google ID tokens
    // as API bearer tokens.
    @Test
    void context_Should_ProvideVerifier_But_NoJwtDecoderBean() {
        contextRunner.run(context -> assertThat(context)
                .hasSingleBean(GoogleIdTokenVerifier.class)
                .doesNotHaveBean(JwtDecoder.class));
    }
}
