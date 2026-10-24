package com.bizflow.bizflow.service;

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

    static final String TOKEN_TYPE_CLAIM = "token_type";
    static final String ROLES_CLAIM = "roles";
    static final String ACCESS = "access";
    static final String REFRESH = "refresh";

    private final SecretKey key;
    @Getter
    private final Duration accessTokenTtl;
    private final Duration refreshTokenTtl;

    public JwtService(@Value("${app.jwt.secret}") String base64Secret,
                      @Value("${app.jwt.access-token-ttl-minutes:15}") long accessTokenMinutes,
                      @Value("${app.jwt.refresh-token-ttl-days:7}") long refreshTokenDays) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret));
        this.accessTokenTtl = Duration.ofMinutes(accessTokenMinutes);
        this.refreshTokenTtl = Duration.ofDays(refreshTokenDays);
    }

    /**
     * Short-lived token used on every request. The business id is the issuer (checked against the
     * BUSINESS_ID header) and the user's roles are embedded so requests can be authorized without a DB call.
     */
    public String generateAccessToken(String email, Long businessId, Collection<String> roles) {
        return buildToken(email, businessId, accessTokenTtl)
                .claim(TOKEN_TYPE_CLAIM, ACCESS)
                .claim(ROLES_CLAIM, List.copyOf(roles))
                .compact();
    }

    /** Long-lived token for obtaining new access tokens. Carries no roles and is rejected by {@link #authenticate}. */
    public String generateRefreshToken(String email, Long businessId) {
        return buildToken(email, businessId, refreshTokenTtl)
                .claim(TOKEN_TYPE_CLAIM, REFRESH)
                .compact();
    }

    /**
     * Validates the token (signature, expiry, issuer, access type) and builds the Authentication
     * with the roles claim as granted authorities.
     *
     * @throws JwtException if the token is invalid, expired, or not an access token
     */
    public Authentication authenticate(String token, String businessId) {
        Claims claims = verifyUserTokenAndExtractPayload(token, businessId);
        if (!ACCESS.equals(claims.get(TOKEN_TYPE_CLAIM, String.class))) {
            throw new JwtException("Token is not an access token");
        }

        List<?> roles = claims.get(ROLES_CLAIM, List.class);
        List<SimpleGrantedAuthority> authorities = roles == null ? List.of()
                : roles.stream().map(role -> new SimpleGrantedAuthority(String.valueOf(role))).toList();
        return UsernamePasswordAuthenticationToken.authenticated(claims.getSubject(), null, authorities);
    }

    private Claims verifyUserTokenAndExtractPayload(String token, String businessId) {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(businessId)
                .clockSkewSeconds(30)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private JwtBuilder buildToken(String email, Long businessId, Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(String.valueOf(businessId))
                .subject(email)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key);
    }
}
