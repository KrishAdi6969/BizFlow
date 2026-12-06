package com.bizflow.bizflow.service.passwordreset;

import java.time.Instant;

/**
 * Published when a reset code is issued. Carries the raw code, which exists only in memory
 * long enough to be emailed; it is never persisted.
 */
public record PasswordResetRequestedEvent(String email, String otp, Instant expiresAt) {

    // Keep the code out of logs if the event is ever printed.
    @Override
    public String toString() {
        return "PasswordResetRequestedEvent[email=" + email + ", expiresAt=" + expiresAt + "]";
    }
}
