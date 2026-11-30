package com.bizflow.bizflow.service;

import com.bizflow.bizflow.exception.GoogleAuthenticationException;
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

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Checks a Google ID token sent by the mobile app: signed by Google (the decoder holds Google's keys),
 * issued by Google, meant for one of our OAuth client IDs, not expired, and for a verified email.
 * With no client IDs configured every token is rejected, so Google sign-in is simply off.
 */
public class GoogleIdTokenVerifier {

    static final Set<String> GOOGLE_ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final String AUTHORIZED_PARTY = "azp";
    private static final String HOSTED_DOMAIN = "hd";

    private final JwtDecoder decoder;
    private final List<String> clientIds;
    private final OAuth2TokenValidator<Jwt> claimsValidator;

    public GoogleIdTokenVerifier(JwtDecoder decoder, List<String> clientIds) {
        this.decoder = decoder;
        this.clientIds = clientIds.stream().map(String::trim).filter(id -> !id.isEmpty()).toList();
        this.claimsValidator = new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtClaimValidator<>(JwtClaimNames.ISS,
                        issuer -> issuer != null && GOOGLE_ISSUERS.contains(issuer.toString())),
                this::validateAudience,
                new JwtClaimValidator<>("email_verified",
                        verified -> Objects.equals(verified, Boolean.TRUE) || "true".equals(verified)),
                new JwtClaimValidator<String>("email", email -> email != null && !email.isBlank()));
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
        return new GoogleUser(jwt.getSubject(), jwt.getClaimAsString("email"),
                jwt.getClaimAsString("given_name"), jwt.getClaimAsString("family_name"), jwt.getClaimAsString(HOSTED_DOMAIN));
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
            accepted = authorizedParty != null && clientIds.contains(authorizedParty)
                    && audience.stream().anyMatch(clientIds::contains);
        }
        return accepted ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN,
                        "The aud/azp claims are not for a configured client ID", null));
    }

    private Jwt decode(String idToken) {
        try {
            return decoder.decode(idToken);
        } catch (JwtException e) {
            throw new GoogleAuthenticationException("Google ID token could not be decoded", e);
        }
    }
}
