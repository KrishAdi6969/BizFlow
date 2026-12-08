package com.bizflow.bizflow.entity.auth;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * A single-use, time-limited password reset code (OTP). Only the BCrypt hash of the emailed code is kept.
 * {@code usedAt} is set when the code is redeemed, replaced by a newer one, or guessed wrong too often.
 */
@Entity
@Table(name = "password_reset_tokens")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PasswordResetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private String otpHash;
    private int failedAttempts;
    private Instant expiresAt;
    private Instant usedAt;
    private Instant createdAt;

    /** True while the code has not been used, replaced or locked out, and has not expired. */
    public boolean isUsable(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }
}
