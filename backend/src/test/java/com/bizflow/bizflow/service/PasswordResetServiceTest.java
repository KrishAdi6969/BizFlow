package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.ResetPasswordRequest;
import com.bizflow.bizflow.entity.auth.PasswordResetToken;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.PasswordResetTokenRepository;
import com.bizflow.bizflow.service.impl.PasswordResetServiceImpl;
import com.bizflow.bizflow.utils.OtpGenerator;
import com.bizflow.bizflow.utils.PasswordResetRequestedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-24T12:00:00Z");
    private static final String EMAIL = "alice@bizflow.com";
    private static final Long USER_ID = 7L;
    private static final String OTP = "042817";
    private static final String OTP_HASH = "hashed-otp";
    private static final String NEW_PASSWORD = "N3w-Passw0rd!";
    private static final int MAX_ATTEMPTS = 5;

    @Mock private AuthRepository authRepository;
    @Mock private PasswordResetTokenRepository tokenRepository;
    @Mock private OtpGenerator otpGenerator;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private ApplicationEventPublisher events;

    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        service = service(Clock.fixed(NOW, ZoneOffset.UTC));
    }

    // ------------------------------------------------------------------
    // requestReset
    // ------------------------------------------------------------------

    @Test
    void requestReset_Should_StoreHashedOtp_And_PublishEmailEvent_When_AccountExists() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user()));
        when(otpGenerator.generate()).thenReturn(OTP);
        when(passwordEncoder.encode(OTP)).thenReturn(OTP_HASH);

        service.requestReset(EMAIL);

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getValue().getOtpHash()).isEqualTo(OTP_HASH);
        assertThat(saved.getValue().getFailedAttempts()).isZero();
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
        assertThat(saved.getValue().getUsedAt()).isNull();

        verify(events).publishEvent(new PasswordResetRequestedEvent(EMAIL, OTP, NOW.plus(Duration.ofMinutes(10))));
    }

    @Test
    void requestReset_Should_InvalidateEarlierCodes_When_NewOneIssued() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user()));
        when(otpGenerator.generate()).thenReturn(OTP);
        when(passwordEncoder.encode(OTP)).thenReturn(OTP_HASH);

        service.requestReset(EMAIL);

        verify(tokenRepository).invalidateUnusedTokens(USER_ID, NOW);
    }

    @Test
    void requestReset_Should_StoreTimesAtWholeSeconds_SoTheDatabaseCannotRoundThemIntoTheFuture() {
        // MySQL DATETIME rounds fractions, which would push created_at past "now" and trip the cooldown
        service = service(Clock.fixed(NOW.plusMillis(700), ZoneOffset.UTC));
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user()));
        when(otpGenerator.generate()).thenReturn(OTP);
        when(passwordEncoder.encode(OTP)).thenReturn(OTP_HASH);

        service.requestReset(EMAIL);

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(saved.capture());
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
    }

    @Test
    void requestReset_Should_DoNothing_When_EmailUnknown() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.empty());

        service.requestReset(EMAIL);

        verifyNoInteractions(tokenRepository, otpGenerator, events);
    }

    @Test
    void requestReset_Should_NotSendAnotherEmail_When_RequestedWithinCooldown() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user()));
        when(tokenRepository.existsByUserIdAndCreatedAtAfter(USER_ID, NOW.minusSeconds(60))).thenReturn(true);

        service.requestReset(EMAIL);

        verify(tokenRepository, never()).save(any());
        verifyNoInteractions(events);
    }

    // ------------------------------------------------------------------
    // resetPassword
    // ------------------------------------------------------------------

    @Test
    void resetPassword_Should_UpdatePassword_RevokeSessions_And_ConsumeOtp_When_OtpValid() {
        User user = user();
        PasswordResetToken token = token(NOW.plusSeconds(60), 0);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user));
        when(tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(USER_ID)).thenReturn(Optional.of(token));
        when(passwordEncoder.matches(OTP, OTP_HASH)).thenReturn(true);
        when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn("new-hash");

        service.resetPassword(request(OTP));

        assertThat(user.getPassword()).isEqualTo("new-hash");
        assertThat(user.getTokenVersion()).isEqualTo(1);
        verify(authRepository).save(user);
        assertThat(token.getUsedAt()).isEqualTo(NOW);
        verify(tokenRepository).save(token);
        verify(tokenRepository).invalidateUnusedTokens(USER_ID, NOW);
    }

    @Test
    void resetPassword_Should_Return400_And_CountTheAttempt_When_OtpWrong() {
        PasswordResetToken token = token(NOW.plusSeconds(60), 0);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user()));
        when(tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(USER_ID)).thenReturn(Optional.of(token));
        when(passwordEncoder.matches("999999", OTP_HASH)).thenReturn(false);

        assertInvalidOtp(() -> service.resetPassword(request("999999")));

        assertThat(token.getFailedAttempts()).isEqualTo(1);
        assertThat(token.getUsedAt()).isNull();
        verify(tokenRepository).save(token);
    }

    @Test
    void resetPassword_Should_BurnTheOtp_When_MaxAttemptsReached() {
        PasswordResetToken token = token(NOW.plusSeconds(60), MAX_ATTEMPTS - 1);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user()));
        when(tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(USER_ID)).thenReturn(Optional.of(token));
        when(passwordEncoder.matches("999999", OTP_HASH)).thenReturn(false);

        assertInvalidOtp(() -> service.resetPassword(request("999999")));

        assertThat(token.getFailedAttempts()).isEqualTo(MAX_ATTEMPTS);
        assertThat(token.getUsedAt()).isEqualTo(NOW);
        assertThat(token.isUsable(NOW)).isFalse();
    }

    @Test
    void resetPassword_Should_Return400_When_OtpExpired() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user()));
        when(tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(USER_ID))
                .thenReturn(Optional.of(token(NOW, 0)));

        assertInvalidOtp(() -> service.resetPassword(request(OTP)));
        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    void resetPassword_Should_Return400_When_NoOutstandingOtp() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user()));
        when(tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(USER_ID)).thenReturn(Optional.empty());

        assertInvalidOtp(() -> service.resetPassword(request(OTP)));
    }

    @Test
    void resetPassword_Should_Return400_When_AccountUnknownOrDisabled() {
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.empty());

        assertInvalidOtp(() -> service.resetPassword(request(OTP)));
        verifyNoInteractions(tokenRepository);
    }

    // ------------------------------------------------------------------
    // Google-only accounts (no password yet) set their first password through the same flow
    // ------------------------------------------------------------------

    @Test
    void requestReset_Should_SendCode_When_AccountHasNoPassword() {
        User googleOnly = user();
        googleOnly.setPassword(null);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(googleOnly));
        when(otpGenerator.generate()).thenReturn(OTP);
        when(passwordEncoder.encode(OTP)).thenReturn(OTP_HASH);

        service.requestReset(EMAIL);

        verify(events).publishEvent(new PasswordResetRequestedEvent(EMAIL, OTP, NOW.plus(Duration.ofMinutes(10))));
    }

    @Test
    void resetPassword_Should_SetFirstPassword_When_AccountHasNoPassword() {
        User googleOnly = user();
        googleOnly.setPassword(null);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(googleOnly));
        when(tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(USER_ID))
                .thenReturn(Optional.of(token(NOW.plusSeconds(60), 0)));
        when(passwordEncoder.matches(OTP, OTP_HASH)).thenReturn(true);
        when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn("new-hash");

        service.resetPassword(request(OTP));

        assertThat(googleOnly.getPassword()).isEqualTo("new-hash");
        verify(authRepository).save(googleOnly);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    // Every failure looks the same to the caller and the password is never touched.
    private void assertInvalidOtp(Runnable call) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(ResponseStatusException.class, ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getReason()).isEqualTo(PasswordResetService.INVALID_OTP_MESSAGE);
                });
        verify(authRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    private PasswordResetService service(Clock clock) {
        return new PasswordResetServiceImpl(authRepository, tokenRepository, otpGenerator, passwordEncoder, events,
                Duration.ofMinutes(10), Duration.ofSeconds(60), MAX_ATTEMPTS, clock);
    }

    private static ResetPasswordRequest request(String otp) {
        return new ResetPasswordRequest(EMAIL, otp, NEW_PASSWORD, NEW_PASSWORD);
    }

    private static User user() {
        return User.builder().id(USER_ID).email(EMAIL).password("old-hash").enabled(true).accountLocked(false).build();
    }

    private static PasswordResetToken token(Instant expiresAt, int failedAttempts) {
        return PasswordResetToken.builder().id(1L).userId(USER_ID).otpHash(OTP_HASH).failedAttempts(failedAttempts)
                .expiresAt(expiresAt).createdAt(NOW.minusSeconds(300)).build();
    }
}
