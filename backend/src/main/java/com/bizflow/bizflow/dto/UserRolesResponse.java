package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.auth.RoleName;

import java.util.Set;

public record UserRolesResponse(Long userId, String email, Set<RoleName> roles) {}
