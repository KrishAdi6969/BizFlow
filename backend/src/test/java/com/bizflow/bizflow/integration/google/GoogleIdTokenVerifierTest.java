package com.bizflow.bizflow.integration.google;

import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tokens are signed with a key pair generated here and the decoder trusts only its public key,
 * so the real verification path runs without ever contacting Google.
 */
class GoogleIdTokenVerifierTest {

    private static final String CLIENT_ID = "web-client.apps.googleusercontent.com";
    private static final String SUB = "112233445566778899";
    private static final String EMAIL = "alice@gmail.com";

    private static final KeyPair GOOGLE_KEYS = generateKeyPair();
    private static final KeyPair OTHER_KEYS = generateKeyPair();

    private final GoogleIdTokenVerifier verifier = verifierFor(List.of("ios-client", CLIENT_ID));

    @Test
    void verify_Should_ReturnGoogleUser_When_TokenIsValid() throws Exception {
        GoogleUser user = verifier.verify(token(claims -> {}));

        assertThat(user).isEqualTo(new GoogleUser(SUB, EMAIL, "Alice", "Smith", null));
    }

    @Test
    void verify_Should_ReturnHostedDomain_When_TokenHasHdClaim() throws Exception {
        GoogleUser user = verifier.verify(token(claims -> claims
                .claim("email", "alice@bizflow.com")
                .claim("hd", "bizflow.com")));

        assertThat(user.hostedDomain()).isEqualTo("bizflow.com");
    }

    @Test
    void verify_Should_AcceptIssuerWithoutScheme() throws Exception {
        GoogleUser user = verifier.verify(token(claims -> claims.issuer("accounts.google.com")));

        assertThat(user.sub()).isEqualTo(SUB);
    }

    @Test
    void verify_Should_AcceptEmailVerifiedSentAsString() throws Exception {
        GoogleUser user = verifier.verify(token(claims -> claims.claim("email_verified", "true")));

        assertThat(user.email()).isEqualTo(EMAIL);
    }

    @Test
    void verify_Should_Throw_When_AudienceIsNotAConfiguredClientId() throws Exception {
        String idToken = token(claims -> claims.audience("someone-elses-app"));

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Throw_When_SeveralAudiencesAndNoAuthorizedParty() throws Exception {
        String idToken = token(claims -> claims.audience(List.of("other", CLIENT_ID)));

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Accept_When_SeveralAudiencesAndAuthorizedPartyIsAConfiguredClientId() throws Exception {
        GoogleUser user = verifier.verify(token(claims -> claims
                .audience(List.of("other", CLIENT_ID))
                .claim("azp", CLIENT_ID)));

        assertThat(user.sub()).isEqualTo(SUB);
    }

    @Test
    void verify_Should_Throw_When_SeveralAudiencesAndAuthorizedPartyIsNotAConfiguredClientId() throws Exception {
        String idToken = token(claims -> claims
                .audience(List.of("other", CLIENT_ID))
                .claim("azp", "other"));

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Throw_When_SeveralAudiencesNoneOfThemConfigured() throws Exception {
        String idToken = token(claims -> claims.audience(List.of("other1", "other2")));

        assertRejected(idToken);
    }

    // Stricter than azp alone: a token for other apps is not accepted just because it names us as azp.
    @Test
    void verify_Should_Throw_When_SeveralAudiencesNoneConfiguredEvenIfAuthorizedPartyIs() throws Exception {
        String idToken = token(claims -> claims
                .audience(List.of("other1", "other2"))
                .claim("azp", CLIENT_ID));

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Throw_When_IssuerIsNotGoogle() throws Exception {
        String idToken = token(claims -> claims.issuer("https://evil.example.com"));

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Throw_When_TokenExpired() throws Exception {
        Instant past = Instant.now().minus(Duration.ofHours(2));
        String idToken = token(claims -> claims
                .issueTime(Date.from(past))
                .expirationTime(Date.from(past.plus(Duration.ofHours(1)))));

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Throw_When_EmailNotVerified() throws Exception {
        String idToken = token(claims -> claims.claim("email_verified", false));

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Throw_When_EmailVerifiedMissing() throws Exception {
        String idToken = token(claims -> claims.claim("email_verified", null));

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Throw_When_EmailMissing() throws Exception {
        String idToken = token(claims -> claims.claim("email", null));

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Throw_When_SignedWithAnotherKey() throws Exception {
        String idToken = sign(claimsBuilder().build(), OTHER_KEYS);

        assertRejected(idToken);
    }

    @Test
    void verify_Should_Throw_When_TokenIsNotAJwt() {
        assertRejected("not-a-jwt");
    }

    @Test
    void verify_Should_RejectEveryToken_When_NoClientIdsConfigured() throws Exception {
        GoogleIdTokenVerifier unconfigured = verifierFor(List.of());
        String idToken = token(claims -> {});

        assertThatThrownBy(() -> unconfigured.verify(idToken))
                .isInstanceOf(GoogleAuthenticationException.class);
    }

    @Test
    void verify_Should_IgnoreBlankClientIds() throws Exception {
        GoogleIdTokenVerifier blankOnly = verifierFor(List.of(" ", ""));
        String idToken = token(claims -> claims.audience(""));

        assertThatThrownBy(() -> blankOnly.verify(idToken))
                .isInstanceOf(GoogleAuthenticationException.class);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private void assertRejected(String idToken) {
        assertThatThrownBy(() -> verifier.verify(idToken))
                .isInstanceOf(GoogleAuthenticationException.class);
    }

    private static GoogleIdTokenVerifier verifierFor(List<String> clientIds) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withPublicKey((RSAPublicKey) GOOGLE_KEYS.getPublic()).build();
        return new GoogleIdTokenVerifier(decoder, clientIds);
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JWTClaimsSet.Builder claimsBuilder() {
        Instant now = Instant.now();
        return new JWTClaimsSet.Builder()
                .issuer("https://accounts.google.com")
                .audience(CLIENT_ID)
                .subject(SUB)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(Duration.ofHours(1))))
                .claim("email", EMAIL)
                .claim("email_verified", true)
                .claim("given_name", "Alice")
                .claim("family_name", "Smith");
    }

    private static String token(Consumer<JWTClaimsSet.Builder> customiser) throws JOSEException {
        JWTClaimsSet.Builder builder = claimsBuilder();
        customiser.accept(builder);
        return sign(builder.build(), GOOGLE_KEYS);
    }

    private static String sign(JWTClaimsSet claims, KeyPair keys) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner(keys.getPrivate()));
        return jwt.serialize();
    }
}
