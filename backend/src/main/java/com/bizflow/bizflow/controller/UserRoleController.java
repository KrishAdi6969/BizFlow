package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AssignRoleRequest;
import com.bizflow.bizflow.dto.UserRolesResponse;
import com.bizflow.bizflow.enums.RoleName;
import com.bizflow.bizflow.service.authentication.RoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/** Role management. Restricted to ROLE_PLATFORM_ADMIN in {@code SecurityConfig}. */
@RestController
@RequestMapping("/api/v1/admin/users/{userId}/roles")
@RequiredArgsConstructor
@Tag(name = "Role management", description = "Roles required: ROLE_PLATFORM_ADMIN. All changes are audit logged.")
public class UserRoleController {
    private final RoleService roleService;

    @GetMapping
    @Operation(summary = "List a user's roles")
    @ApiResponse(responseCode = "404", description = "User not found")
    public UserRolesResponse list(@PathVariable Long userId) {
        return roleService.getRoles(userId);
    }

    @PostMapping
    @Operation(summary = "Assign a role to a user", description = "Idempotent: assigning a role the user already has is a no-op.")
    @ApiResponse(responseCode = "404", description = "User not found")
    public UserRolesResponse assign(@PathVariable Long userId, @Valid @RequestBody AssignRoleRequest request,
                                    Principal principal) {
        return roleService.assignRole(userId, request.role(), principal == null ? null : principal.getName());
    }

    @DeleteMapping("/{role}")
    @Operation(summary = "Remove a role from a user")
    @ApiResponse(responseCode = "404", description = "User not found")
    @ApiResponse(responseCode = "409", description = "Would remove the last ROLE_PLATFORM_ADMIN")
    public UserRolesResponse revoke(@PathVariable Long userId, @PathVariable RoleName role, Principal principal) {
        return roleService.revokeRole(userId, role, principal == null ? null : principal.getName());
    }
}
