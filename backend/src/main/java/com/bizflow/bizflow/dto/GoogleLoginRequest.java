package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * @param idToken Google ID token the mobile app received from Google Sign-In
 */
public record GoogleLoginRequest(
        @NotBlank(message = "ID token can not be empty")
        String idToken
) {}
