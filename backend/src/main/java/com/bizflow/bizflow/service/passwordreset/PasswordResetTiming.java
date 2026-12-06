package com.bizflow.bizflow.service.passwordreset;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/** Timing and retry limits for a password reset code. */
@Component
record PasswordResetTiming(Duration otpTtl, Duration resendCooldown, int maxAttempts, Clock clock) {
    @Autowired
    PasswordResetTiming(@Value("${app.password-reset.otp-ttl-minutes:10}") long ttlMinutes,
                        @Value("${app.password-reset.resend-cooldown-seconds:60}") long cooldownSeconds,
                        @Value("${app.password-reset.max-attempts:5}") int maxAttempts) {
        this(Duration.ofMinutes(ttlMinutes), Duration.ofSeconds(cooldownSeconds), maxAttempts, Clock.systemUTC());
    }
}
