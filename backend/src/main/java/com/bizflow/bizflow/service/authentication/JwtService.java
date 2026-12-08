package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.repository.AuthRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;

@Service
public class JwtService {
    private static final long ALLOWED_CLOCK_SKEW_SECONDS = 30;

    static final String TOKEN_TYPE_CLAIM = "token_type";
    static final String ROLES_CLAIM = "roles";
    static final String TOKEN_VERSION_CLAIM = "ver";
    static final String ACCESS = "access";
    static final String REFRESH = "refresh";

    private final SecretKey key;
    @Getter
    private final Duration accessTokenTtl;
    private final Duration refreshTokenTtl;
    private final AuthRepository authRepository;

    public JwtService(@Value("${app.jwt.secret}") String base64Secret,
                      @Value("${app.jwt.access-token-ttl-minutes:15}") long accessTokenMinutes,
                      @Value("${app.jwt.refresh-token-ttl-days:7}") long refreshTokenDays,
                      AuthRepository authRepository) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret));
        this.accessTokenTtl = Duration.ofMinutes(accessTokenMinutes);
        this.refreshTokenTtl = Duration.ofDays(refreshTokenDays);
        this.authRepository = authRepository;
    }

    /**
     * Short-lived token used on every request. The business id is the issuer (checked against the
     * BUSINESS_ID header) and the user's roles are embedded so requests can be authorized without loading the user.
     * {@code tokenVersion} is the user's current version; the token stops working once that version changes.
     */
    public String generateAccessToken(String email, Long businessId, Collection<String> roles, int tokenVersion) {
        JwtBuilder claims = buildToken(email, businessId, accessTokenTtl, tokenVersion);
        return claims.claim(TOKEN_TYPE_CLAIM, ACCESS).claim(ROLES_CLAIM, List.copyOf(roles)).compact();
    }

    /** Long-lived token for obtaining new access tokens. Carries no roles and is rejected by {@link #authenticate}. */
    public String generateRefreshToken(String email, Long businessId, int tokenVersion) {
        return buildToken(email, businessId, refreshTokenTtl, tokenVersion)
                .claim(TOKEN_TYPE_CLAIM, REFRESH)
                .compact();
    }

    /**
     * Validates the token (signature, expiry, issuer, access type, not revoked) and builds the Authentication
     * with the roles claim as granted authorities.
     *
     * @throws JwtException if the token is invalid, expired, revoked, or not an access token
     */
    public Authentication authenticate(String token, String businessId) {
        Claims claims = verifyCurrentToken(token, businessId, ACCESS);

        List<?> roles = claims.get(ROLES_CLAIM, List.class);
        List<SimpleGrantedAuthority> authorities = List.of();
        if (roles != null) {
            authorities = roles.stream().map(String::valueOf).map(SimpleGrantedAuthority::new).toList();
        }
        return UsernamePasswordAuthenticationToken.authenticated(claims.getSubject(), null, authorities);
    }

    /**
     * Validates a refresh token the same way and returns the user's email. Refresh tokens issued before
     * the user's last password reset are rejected.
     *
     * @throws JwtException if the token is invalid, expired, revoked, or not a refresh token
     */
    public String verifyRefreshToken(String token, String businessId) {
        return verifyCurrentToken(token, businessId, REFRESH).getSubject();
    }

    // Shared checks for both token types, including the revocation check against the user's current version.
    private Claims verifyCurrentToken(String token, String businessId, String expectedType) {
        Claims claims = verifyUserTokenAndExtractPayload(token, businessId);
        if (!expectedType.equals(claims.get(TOKEN_TYPE_CLAIM, String.class))) {
            throw new JwtException("Expected a " + expectedType + " token");
        }
        Integer tokenVersion = claims.get(TOKEN_VERSION_CLAIM, Integer.class);
        boolean current = tokenVersion != null && hasCurrentVersion(claims.getSubject(), tokenVersion);
        if (!current) {
            throw new JwtException("Token has been revoked");
        }
        return claims;
    }

    private boolean hasCurrentVersion(String email, Integer tokenVersion) {
        return authRepository.findTokenVersionByEmail(email).map(tokenVersion::equals).orElse(false);
    }

    private Claims verifyUserTokenAndExtractPayload(String token, String businessId) {
        var parser = Jwts.parser().verifyWith(key).requireIssuer(businessId)
                .clockSkewSeconds(ALLOWED_CLOCK_SKEW_SECONDS).build();
        return parser.parseSignedClaims(token).getPayload();
    }

    private JwtBuilder buildToken(String email, Long businessId, Duration ttl, int tokenVersion) {
        Instant now = Instant.now();
        Date issuedAt = Date.from(now);
        Date expiresAt = Date.from(now.plus(ttl));
        var claims = Jwts.builder().issuer(String.valueOf(businessId)).subject(email);
        claims.claim(TOKEN_VERSION_CLAIM, tokenVersion).issuedAt(issuedAt).expiration(expiresAt);
        return claims.signWith(key);
    }
}
