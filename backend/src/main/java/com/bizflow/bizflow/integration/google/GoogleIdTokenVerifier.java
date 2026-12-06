package com.bizflow.bizflow.integration.google;

import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Checks a Google ID token sent by the mobile app: signed by Google (the decoder holds Google's keys),
 * issued by Google, meant for one of our OAuth client IDs, not expired, and for a verified email.
 * With no client IDs configured every token is rejected, so Google sign-in is simply off.
 */
@Component
public class GoogleIdTokenVerifier {

    private static final String GOOGLE_JWK_SET_URI = "https://www.googleapis.com/oauth2/v3/certs";

    static final Set<String> GOOGLE_ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final String AUTHORIZED_PARTY = "azp";
    private static final String HOSTED_DOMAIN = "hd";

    private final JwtDecoder decoder;
    private final List<String> clientIds;
    private final OAuth2TokenValidator<Jwt> claimsValidator;

    @Autowired
    GoogleIdTokenVerifier(
            @Value("${app.google.client-ids:}") List<String> clientIds,
            @Value("${app.google.jwks-connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${app.google.jwks-read-timeout-ms:5000}") long readTimeoutMs) {
        this(defaultDecoder(connectTimeoutMs, readTimeoutMs), clientIds);
    }

    public GoogleIdTokenVerifier(JwtDecoder decoder, List<String> clientIds) {
        this.decoder = decoder;
        this.clientIds = clientIds.stream().map(String::trim).filter(id -> !id.isEmpty()).toList();
        var issuer = new JwtClaimValidator<>(JwtClaimNames.ISS, GoogleIdTokenVerifier::isGoogleIssuer);
        var verifiedEmail = new JwtClaimValidator<>("email_verified", GoogleIdTokenVerifier::isVerified);
        var email = new JwtClaimValidator<String>("email", GoogleIdTokenVerifier::hasAddress);
        var timestamp = new JwtTimestampValidator();
        OAuth2TokenValidator<Jwt> audience = this::validateAudience;
        this.claimsValidator = new DelegatingOAuth2TokenValidator<>(timestamp, issuer, audience, verifiedEmail, email);
    }

    private static JwtDecoder defaultDecoder(long connectTimeoutMs, long readTimeoutMs) {
        Duration connectTimeout = Duration.ofMillis(connectTimeoutMs);
        Duration readTimeout = Duration.ofMillis(readTimeoutMs);
        return googleIdTokenDecoder(GOOGLE_JWK_SET_URI, connectTimeout, readTimeout);
    }

    /** Builds a private decoder whose signing keys are fetched lazily and cached. */
    static JwtDecoder googleIdTokenDecoder(String jwkSetUri, Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);
        return NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .restOperations(new RestTemplate(requestFactory))
                .build();
    }

    private static boolean isGoogleIssuer(Object issuer) {
        return issuer != null && GOOGLE_ISSUERS.contains(issuer.toString());
    }

    private static boolean isVerified(Object verified) {
        return Objects.equals(verified, Boolean.TRUE) || "true".equals(verified);
    }

    private static boolean hasAddress(String email) {
        return email != null && !email.isBlank();
    }

    /**
     * @throws GoogleAuthenticationException if the token fails any check
     */
    public GoogleUser verify(String idToken) {
        if (clientIds.isEmpty()) {
            throw new GoogleAuthenticationException("Google sign-in is not configured (no client IDs)");
        }
        Jwt jwt = decode(idToken);
        OAuth2TokenValidatorResult result = claimsValidator.validate(jwt);
        if (result.hasErrors()) {
            throw new GoogleAuthenticationException("Google ID token rejected: " + result.getErrors());
        }
        String email = jwt.getClaimAsString("email");
        String givenName = jwt.getClaimAsString("given_name");
        String familyName = jwt.getClaimAsString("family_name");
        String hostedDomain = jwt.getClaimAsString(HOSTED_DOMAIN);
        return new GoogleUser(jwt.getSubject(), email, givenName, familyName, hostedDomain);
    }

    /*
     * One audience: it must be one of our client IDs. Several audiences: one of them must be ours and the
     * authorized party (azp), the client the token was actually issued to, must be one of our client IDs too.
     */
    private OAuth2TokenValidatorResult validateAudience(Jwt jwt) {
        List<String> audience = jwt.getAudience();
        boolean accepted;
        if (audience == null || audience.isEmpty()) {
            accepted = false;
        } else if (audience.size() == 1) {
            accepted = clientIds.contains(audience.getFirst());
        } else {
            String authorizedParty = jwt.getClaimAsString(AUTHORIZED_PARTY);
            boolean knownParty = authorizedParty != null && clientIds.contains(authorizedParty);
            accepted = knownParty && audience.stream().anyMatch(clientIds::contains);
        }
        if (accepted) {
            return OAuth2TokenValidatorResult.success();
        }
        String message = "The aud/azp claims are not for a configured client ID";
        var error = new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, message, null);
        return OAuth2TokenValidatorResult.failure(error);
    }

    private Jwt decode(String idToken) {
        try {
            return decoder.decode(idToken);
        } catch (JwtException e) {
            throw new GoogleAuthenticationException("Google ID token could not be decoded", e);
        }
    }
}
