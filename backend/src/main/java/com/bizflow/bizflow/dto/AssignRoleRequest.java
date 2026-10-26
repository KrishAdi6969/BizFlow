package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.RoleName;
import jakarta.validation.constraints.NotNull;

public record AssignRoleRequest(
        @NotNull(message = "Role can not be null")
        RoleName role
) {}
