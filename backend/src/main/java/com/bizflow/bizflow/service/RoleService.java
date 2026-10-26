package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.UserRolesResponse;
import com.bizflow.bizflow.entity.auth.Role;
import com.bizflow.bizflow.enums.RoleName;
import com.bizflow.bizflow.entity.auth.User;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Manages user role assignments. Every change is written to {@code role_audit_logs}
 * in the same transaction as the change itself.
 */
public interface RoleService {

    static Set<RoleName> roleNames(User user) {
        return user.getRoles().stream().map(Role::getName)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(RoleName.class)));
    }

    /** Gives a newly registered user {@code ROLE_BUSINESS_MANAGER}. Audited with no actor (system change). */
    void assignDefaultRole(User user);

     UserRolesResponse getRoles(Long userId);

    /** Grants a role. Idempotent: granting a role the user already has changes nothing and is not audited. */
     UserRolesResponse assignRole(Long userId, RoleName roleName, String actorEmail);

    /**
     * Removes a role. Idempotent like {@link #assignRole}.
     *
     * @throws ResponseStatusException 409 if this would remove the last {@code ROLE_PLATFORM_ADMIN}
     */
     UserRolesResponse revokeRole(Long userId, RoleName roleName, String actorEmail);
}
