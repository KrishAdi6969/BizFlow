package com.bizflow.bizflow.utils;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Creates the one-time codes emailed for password resets. Only a BCrypt hash of the code is stored,
 * because a fast hash of a 6-digit number could be reversed by trying every value.
 */
@Component
public class OtpGenerator {

    private static final int BOUND = 1_000_000;

    private final SecureRandom random = new SecureRandom();

    /** Random 6-digit code, zero-padded so every value from 000000 to 999999 is possible. */
    public String generate() {
        return String.format("%06d", random.nextInt(BOUND));
    }
}
