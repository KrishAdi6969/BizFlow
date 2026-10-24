package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.auth.RoleName;
import jakarta.validation.constraints.NotNull;

public record AssignRoleRequest(
        @NotNull(message = "Role can not be null")
        RoleName role
) {}
