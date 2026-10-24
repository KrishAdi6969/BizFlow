package com.bizflow.bizflow.service;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = Encoders.BASE64.encode(Jwts.SIG.HS256.key().build().getEncoded());
    private static final String EMAIL = "alice@bizflow.com";
    private static final Long BUSINESS_ID = 20L;

    private final JwtService jwtService = new JwtService(SECRET, 15, 7);

    @Test
    void authenticate_Should_ReturnUserWithRoles_When_AccessTokenIsValid() {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_BUSINESS_MANAGER"));

        Authentication auth = jwtService.authenticate(token, "20");

        assertThat(auth.isAuthenticated()).isTrue();
        assertThat(auth.getName()).isEqualTo(EMAIL);
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_BUSINESS_MANAGER");
    }

    @Test
    void authenticate_Should_Reject_RefreshToken() {
        String refresh = jwtService.generateRefreshToken(EMAIL, BUSINESS_ID);

        assertThatThrownBy(() -> jwtService.authenticate(refresh, "20")).isInstanceOf(JwtException.class);
    }

    @Test
    void authenticate_Should_Reject_ExpiredToken() {
        JwtService alreadyExpired = new JwtService(SECRET, -5, 7);
        String token = alreadyExpired.generateAccessToken(EMAIL, BUSINESS_ID, List.of());

        assertThatThrownBy(() -> jwtService.authenticate(token, "20")).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void authenticate_Should_Reject_TokenForAnotherBusiness() {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of());

        assertThatThrownBy(() -> jwtService.authenticate(token, "999")).isInstanceOf(JwtException.class);
    }

    @Test
    void authenticate_Should_Reject_TokenSignedWithAnotherKey() {
        JwtService otherKey = new JwtService(Encoders.BASE64.encode(Jwts.SIG.HS256.key().build().getEncoded()), 15, 7);
        String forged = otherKey.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_PLATFORM_ADMIN"));

        assertThatThrownBy(() -> jwtService.authenticate(forged, "20")).isInstanceOf(JwtException.class);
    }
}
