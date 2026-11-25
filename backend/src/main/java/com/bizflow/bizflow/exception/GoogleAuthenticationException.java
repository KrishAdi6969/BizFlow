package com.bizflow.bizflow.exception;

import org.springframework.security.core.AuthenticationException;

/**
 * Google sign-in was refused (bad or expired ID token, wrong audience, unverified email, unusable account).
 * The message is for logs only; clients get one generic 401 so nothing about the cause leaks.
 */
public class GoogleAuthenticationException extends AuthenticationException {
    public GoogleAuthenticationException(String message) {
        super(message);
    }

    public GoogleAuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
