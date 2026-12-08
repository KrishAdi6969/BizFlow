package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.repository.AuthRepository;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtServiceTest {

    private static final String SECRET = Encoders.BASE64.encode(Jwts.SIG.HS256.key().build().getEncoded());
    private static final String EMAIL = "alice@bizflow.com";
    private static final Long BUSINESS_ID = 20L;
    private static final int TOKEN_VERSION = 0;

    private final AuthRepository authRepository = mock(AuthRepository.class);
    private final JwtService jwtService = new JwtService(SECRET, 15, 7, authRepository);

    @BeforeEach
    void setUp() {
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.of(TOKEN_VERSION));
    }

    @Test
    void authenticate_Should_ReturnUserWithRoles_When_AccessTokenIsValid() {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_BUSINESS_MANAGER"), TOKEN_VERSION);

        Authentication auth = jwtService.authenticate(token, "20");

        assertThat(auth.isAuthenticated()).isTrue();
        assertThat(auth.getName()).isEqualTo(EMAIL);
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_BUSINESS_MANAGER");
    }

    @Test
    void authenticate_Should_Reject_RefreshToken() {
        String refresh = jwtService.generateRefreshToken(EMAIL, BUSINESS_ID, TOKEN_VERSION);

        assertThatThrownBy(() -> jwtService.authenticate(refresh, "20")).isInstanceOf(JwtException.class);
    }

    @Test
    void authenticate_Should_Reject_ExpiredToken() {
        JwtService alreadyExpired = new JwtService(SECRET, -5, 7, authRepository);
        String token = alreadyExpired.generateAccessToken(EMAIL, BUSINESS_ID, List.of(), TOKEN_VERSION);

        assertThatThrownBy(() -> jwtService.authenticate(token, "20")).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void authenticate_Should_Reject_TokenForAnotherBusiness() {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of(), TOKEN_VERSION);

        assertThatThrownBy(() -> jwtService.authenticate(token, "999")).isInstanceOf(JwtException.class);
    }

    @Test
    void authenticate_Should_Reject_TokenSignedWithAnotherKey() {
        JwtService otherKey = new JwtService(Encoders.BASE64.encode(Jwts.SIG.HS256.key().build().getEncoded()), 15, 7, authRepository);
        String forged = otherKey.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_PLATFORM_ADMIN"), TOKEN_VERSION);

        assertThatThrownBy(() -> jwtService.authenticate(forged, "20")).isInstanceOf(JwtException.class);
    }

    // ------------------------------------------------------------------
    // revocation (password reset bumps the user's token version)
    // ------------------------------------------------------------------

    @Test
    void authenticate_Should_Reject_AccessTokenIssuedBeforePasswordReset() {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_BUSINESS_MANAGER"), TOKEN_VERSION);
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.of(TOKEN_VERSION + 1));

        assertThatThrownBy(() -> jwtService.authenticate(token, "20"))
                .isInstanceOf(JwtException.class)
                .hasMessageContaining("revoked");
    }

    @Test
    void authenticate_Should_Reject_When_UserIsNoLongerActive() {
        String token = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of("ROLE_BUSINESS_MANAGER"), TOKEN_VERSION);
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> jwtService.authenticate(token, "20")).isInstanceOf(JwtException.class);
    }

    @Test
    void verifyRefreshToken_Should_ReturnEmail_When_TokenIsCurrent() {
        String refresh = jwtService.generateRefreshToken(EMAIL, BUSINESS_ID, TOKEN_VERSION);

        assertThat(jwtService.verifyRefreshToken(refresh, "20")).isEqualTo(EMAIL);
    }

    @Test
    void verifyRefreshToken_Should_Reject_RefreshTokenIssuedBeforePasswordReset() {
        String refresh = jwtService.generateRefreshToken(EMAIL, BUSINESS_ID, TOKEN_VERSION);
        when(authRepository.findTokenVersionByEmail(EMAIL)).thenReturn(Optional.of(TOKEN_VERSION + 1));

        assertThatThrownBy(() -> jwtService.verifyRefreshToken(refresh, "20")).isInstanceOf(JwtException.class);
    }

    @Test
    void verifyRefreshToken_Should_Reject_AccessToken() {
        String access = jwtService.generateAccessToken(EMAIL, BUSINESS_ID, List.of(), TOKEN_VERSION);

        assertThatThrownBy(() -> jwtService.verifyRefreshToken(access, "20")).isInstanceOf(JwtException.class);
    }
}
