package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.ResetPasswordRequest;
import com.bizflow.bizflow.entity.auth.PasswordResetToken;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.PasswordResetTokenRepository;
import com.bizflow.bizflow.utils.PasswordResetRequestedEvent;
import com.bizflow.bizflow.service.PasswordResetService;
import com.bizflow.bizflow.utils.OtpGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;


@Service
public class PasswordResetServiceImpl implements PasswordResetService {

    private final AuthRepository authRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final OtpGenerator otpGenerator;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;
    private final Duration otpTtl;
    private final Duration resendCooldown;
    private final int maxAttempts;
    private final Clock clock;

    @Autowired
    public PasswordResetServiceImpl(AuthRepository authRepository, PasswordResetTokenRepository tokenRepository,
                                    OtpGenerator otpGenerator, PasswordEncoder passwordEncoder,
                                    ApplicationEventPublisher events,
                                    @Value("${app.password-reset.otp-ttl-minutes:10}") long otpTtlMinutes,
                                    @Value("${app.password-reset.resend-cooldown-seconds:60}") long resendCooldownSeconds,
                                    @Value("${app.password-reset.max-attempts:5}") int maxAttempts) {
        this(authRepository, tokenRepository, otpGenerator, passwordEncoder, events,
                Duration.ofMinutes(otpTtlMinutes), Duration.ofSeconds(resendCooldownSeconds), maxAttempts, Clock.systemUTC());
    }

    public PasswordResetServiceImpl(AuthRepository authRepository, PasswordResetTokenRepository tokenRepository,
                             OtpGenerator otpGenerator, PasswordEncoder passwordEncoder,
                             ApplicationEventPublisher events, Duration otpTtl, Duration resendCooldown,
                             int maxAttempts, Clock clock) {
        this.authRepository = authRepository;
        this.tokenRepository = tokenRepository;
        this.otpGenerator = otpGenerator;
        this.passwordEncoder = passwordEncoder;
        this.events = events;
        this.otpTtl = otpTtl;
        this.resendCooldown = resendCooldown;
        this.maxAttempts = maxAttempts;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void requestReset(String email) {
        Instant now = now();
        authRepository.findUserByEmailAndEnabled(email, true)
                .filter(user ->
                        !tokenRepository.existsByUserIdAndCreatedAtAfter(user.getId(), now.minus(resendCooldown)))
                .ifPresent(user -> issueOtp(user, now));
    }

    // No rollback on a rejected code, so the failed attempt recorded before throwing is kept.
    @Override
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void resetPassword(ResetPasswordRequest passwordRequest) {
        Instant now = now();
        User user = authRepository.findUserByEmailAndEnabled(passwordRequest.email(), true)
                .orElseThrow(PasswordResetServiceImpl::invalidOtp);

        PasswordResetToken token = tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(user.getId())
                .filter(t -> t.isUsable(now))
                .orElseThrow(PasswordResetServiceImpl::invalidOtp);

        if (!passwordEncoder.matches(passwordRequest.otp(), token.getOtpHash())) {
            recordFailedAttempt(token, now);
            throw invalidOtp();
        }

        user.setPassword(passwordEncoder.encode(passwordRequest.password()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        authRepository.save(user);

        token.setUsedAt(now);
        tokenRepository.save(token);
        tokenRepository.invalidateUnusedTokens(user.getId(), now);
    }

    // Replaces any outstanding code with a fresh one and hands the raw code to the mailer.
    private void issueOtp(User user, Instant now) {
        tokenRepository.invalidateUnusedTokens(user.getId(), now);

        String otp = otpGenerator.generate();
        Instant expiresAt = now.plus(otpTtl);
        tokenRepository.save(PasswordResetToken.builder()
                .userId(user.getId())
                .otpHash(passwordEncoder.encode(otp))
                .expiresAt(expiresAt)
                .createdAt(now)
                .build());

        events.publishEvent(new PasswordResetRequestedEvent(user.getEmail(), otp, expiresAt));
    }

    // A 6-digit code is guessable, so it is burned once it has been entered wrong too often.
    private void recordFailedAttempt(PasswordResetToken token, Instant now) {
        token.setFailedAttempts(token.getFailedAttempts() + 1);
        if (token.getFailedAttempts() >= maxAttempts) {
            token.setUsedAt(now);
        }
        tokenRepository.save(token);
    }

    // Whole seconds, matching the DATETIME columns; MySQL would otherwise round fractions, possibly into the future.
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }

    private static ResponseStatusException invalidOtp() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_OTP_MESSAGE);
    }

}
