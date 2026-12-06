package com.bizflow.bizflow.service.passwordreset;

import com.bizflow.bizflow.entity.auth.PasswordResetToken;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.PasswordResetTokenRepository;
import com.bizflow.bizflow.utils.OtpGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

/** Manages reset-code issuance, verification, and invalidation in the caller's transaction. */
@Component
@RequiredArgsConstructor
class PasswordResetCodes {

    private static final String INVALID_OTP_MESSAGE = "The reset code is incorrect or has expired.";

    private final PasswordResetTokenRepository tokenRepository;
    private final OtpGenerator otpGenerator;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;

    void issueIfEligible(User user, Instant now, PasswordResetTiming timing) {
        if (canIssueOtp(user, now, timing)) {
            issueOtp(user, now, timing);
        }
    }

    private boolean canIssueOtp(User user, Instant now, PasswordResetTiming timing) {
        Instant cooldownStart = now.minus(timing.resendCooldown());
        return !tokenRepository.existsByUserIdAndCreatedAtAfter(user.getId(), cooldownStart);
    }

    // Replaces any outstanding code with a fresh one and hands the raw code to the mailer.
    private void issueOtp(User user, Instant now, PasswordResetTiming timing) {
        tokenRepository.invalidateUnusedTokens(user.getId(), now);

        String otp = otpGenerator.generate();
        Instant expiresAt = now.plus(timing.otpTtl());
        String otpHash = passwordEncoder.encode(otp);
        var pending = PasswordResetToken.builder().userId(user.getId()).otpHash(otpHash);
        PasswordResetToken token = pending.expiresAt(expiresAt).createdAt(now).build();
        tokenRepository.save(token);

        events.publishEvent(new PasswordResetRequestedEvent(user.getEmail(), otp, expiresAt));
    }

    PasswordResetToken verify(Long userId, String otp, Instant now, int maxAttempts) {
        var latest = tokenRepository.findFirstByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(userId);
        var usable = latest.filter(candidate -> candidate.isUsable(now));
        PasswordResetToken token = usable.orElseThrow(PasswordResetCodes::invalidOtp);
        if (!passwordEncoder.matches(otp, token.getOtpHash())) {
            recordFailedAttempt(token, now, maxAttempts);
            throw invalidOtp();
        }
        return token;
    }

    void consume(Long userId, PasswordResetToken token, Instant now) {
        token.setUsedAt(now);
        tokenRepository.save(token);
        tokenRepository.invalidateUnusedTokens(userId, now);
    }

    // A 6-digit code is guessable, so it is burned once it has been entered wrong too often.
    private void recordFailedAttempt(PasswordResetToken token, Instant now, int maxAttempts) {
        token.setFailedAttempts(token.getFailedAttempts() + 1);
        if (token.getFailedAttempts() >= maxAttempts) {
            token.setUsedAt(now);
        }
        tokenRepository.save(token);
    }

    static ResponseStatusException invalidOtp() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_OTP_MESSAGE);
    }
}
