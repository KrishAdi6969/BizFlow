package com.bizflow.bizflow.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;

@Service
public class JwtService {

    private final SecretKey key;
    private final Duration accessTokenTtl;

    public JwtService(@Value("${app.jwt.secret}") String base64Secret,
                      @Value("${app.jwt.access-token-ttl-minutes:15}") long accessTokenMinutes) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret));
        this.accessTokenTtl = Duration.ofMinutes(accessTokenMinutes);
    }

    public String generateToken(String email, Long businessId) {
        return Jwts.builder()
                .issuer(String.valueOf(businessId))
                .subject(email)
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plus(accessTokenTtl)))
                .claims(new HashMap<>())
                .signWith(key)
                .compact();
    }

    public Claims verifyUserTokenAndExtractPayload(String token, String businessId) {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(businessId)
                .clockSkewSeconds(30)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Validates the token (signature, expiry, issuer) and builds the Authentication.
     */
    public Authentication authenticate(String token, String businessId) {
        Claims claims = verifyUserTokenAndExtractPayload(token, businessId);

        return UsernamePasswordAuthenticationToken.authenticated(claims.getSubject(), null, new ArrayList<>());
    }

}
