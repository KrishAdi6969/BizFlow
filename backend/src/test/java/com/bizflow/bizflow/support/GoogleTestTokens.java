package com.bizflow.bizflow.support;

import com.bizflow.bizflow.integration.google.GoogleIdTokenVerifier;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Signs fake Google ID tokens with a locally generated key; nothing here contacts Google. */
public final class GoogleTestTokens {

    public static final String CLIENT_ID = "qa-web-client.apps.googleusercontent.com";
    private static final KeyPair GOOGLE_KEYS = generate();
    private static final KeyPair OTHER_KEYS = generate();

    private GoogleTestTokens() {}

    public static GoogleIdTokenVerifier verifier() {
        return new GoogleIdTokenVerifier(
                NimbusJwtDecoder.withPublicKey((RSAPublicKey) GOOGLE_KEYS.getPublic()).build(), List.of(CLIENT_ID));
    }

    public static String token(String sub, String email, Consumer<JWTClaimsSet.Builder> customiser) {
        return sign(builder(sub, email, customiser), GOOGLE_KEYS);
    }

    public static String token(String sub, String email) {
        return token(sub, email, b -> {});
    }

    public static String tokenSignedByOtherKey(String sub, String email) {
        return sign(builder(sub, email, b -> {}), OTHER_KEYS);
    }

    public static String uniqueSub() {
        return "sub-" + UUID.randomUUID();
    }

    private static JWTClaimsSet builder(String sub, String email, Consumer<JWTClaimsSet.Builder> customiser) {
        Instant now = Instant.now();
        JWTClaimsSet.Builder b = new JWTClaimsSet.Builder()
                .issuer("https://accounts.google.com")
                .audience(CLIENT_ID)
                .subject(sub)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(Duration.ofHours(1))))
                .claim("email", email)
                .claim("email_verified", true)
                .claim("given_name", "Alice")
                .claim("family_name", "Smith");
        customiser.accept(b);
        return b.build();
    }

    private static String sign(JWTClaimsSet claims, KeyPair keys) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            jwt.sign(new RSASSASigner(keys.getPrivate()));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static KeyPair generate() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            return g.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
