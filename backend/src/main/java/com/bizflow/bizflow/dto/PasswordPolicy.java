package com.bizflow.bizflow.dto;

/**
 * Password rules shared by sign-up and password reset so both enforce the same policy.
 * 72 is BCrypt's input limit; anything longer would be silently truncated.
 */
public final class PasswordPolicy {

    public static final String PATTERN = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,72}$";
    public static final String MESSAGE =
            "Password must be 8-72 characters and include an uppercase letter, a lowercase letter, a number and a special character";

    private PasswordPolicy() {
    }
}
