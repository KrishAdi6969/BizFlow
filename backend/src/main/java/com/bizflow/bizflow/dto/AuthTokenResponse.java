package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.auth.RoleName;

import java.util.Set;

/**
 * Body of a successful login.
 *
 * @param accessToken  short-lived JWT to send as {@code Authorization: Bearer <token>}
 * @param refreshToken long-lived JWT; rejected if used as an access token
 * @param tokenType    always {@code Bearer}
 * @param expiresIn    access token lifetime in seconds
 * @param businessId   value to send in the {@code BUSINESS_ID} header
 * @param roles        roles granted to the user
 */
public record AuthTokenResponse(String accessToken, String refreshToken, String tokenType,
                                long expiresIn, Long businessId, Set<RoleName> roles) {}
