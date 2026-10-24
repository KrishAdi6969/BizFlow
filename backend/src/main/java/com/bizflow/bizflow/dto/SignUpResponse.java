package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.auth.RoleName;

import java.util.Set;

/** Body of a successful (201) sign-up. Never includes the password hash. */
public record SignUpResponse(Long id, String email, Set<RoleName> roles) {}
