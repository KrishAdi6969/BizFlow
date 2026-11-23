package com.bizflow.bizflow.config;

import com.bizflow.bizflow.service.GoogleIdTokenVerifier;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.security.KeyPairGenerator;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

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

    // A JWKS endpoint that accepts the connection but never answers must not block a sign-in request forever.
    @Test
    void googleIdTokenDecoder_Should_GiveUp_When_JwkSetEndpointDoesNotAnswer() throws Exception {
        try (ServerSocket silentServer = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
            String jwkSetUri = "http://127.0.0.1:" + silentServer.getLocalPort() + "/certs";
            JwtDecoder decoder = GoogleAuthConfig.googleIdTokenDecoder(
                    jwkSetUri, Duration.ofMillis(200), Duration.ofMillis(200));
            String idToken = signedToken();

            assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
                    assertThatThrownBy(() -> decoder.decode(idToken)).isInstanceOf(JwtException.class));
        }
    }

    private static String signedToken() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("key-1").build(),
                new JWTClaimsSet.Builder().subject("112233445566778899").build());
        jwt.sign(new RSASSASigner(generator.generateKeyPair().getPrivate()));
        return jwt.serialize();
    }
}
