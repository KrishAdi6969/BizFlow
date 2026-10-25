package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.RoleName;

import java.util.Set;

/** Body of a successful (201) sign-up. Never includes the password hash. */
public record SignUpResponse(Long id, String email, Set<RoleName> roles) {}
