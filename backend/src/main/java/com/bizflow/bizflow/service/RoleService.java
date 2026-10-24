package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.UserRolesResponse;
import com.bizflow.bizflow.entity.auth.Role;
import com.bizflow.bizflow.entity.auth.RoleAuditLog;
import com.bizflow.bizflow.entity.auth.RoleName;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.RoleAuditLogRepository;
import com.bizflow.bizflow.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Manages user role assignments. Every change is written to {@code role_audit_logs}
 * in the same transaction as the change itself.
 */
@Service
@RequiredArgsConstructor
public class RoleService {

    private final AuthRepository authRepository;
    private final RoleRepository roleRepository;
    private final RoleAuditLogRepository roleAuditLogRepository;

    static Set<RoleName> roleNames(User user) {
        return user.getRoles().stream().map(Role::getName)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(RoleName.class)));
    }

    /** Gives a newly registered user {@code ROLE_BUSINESS_MANAGER}. Audited with no actor (system change). */
    @Transactional
    public void assignDefaultRole(User user) {
        addRole(user, findRole(RoleName.ROLE_BUSINESS_MANAGER), null);
    }

    @Transactional(readOnly = true)
    public UserRolesResponse getRoles(Long userId) {
        return toResponse(findUser(userId));
    }

    /** Grants a role. Idempotent: granting a role the user already has changes nothing and is not audited. */
    @Transactional
    public UserRolesResponse assignRole(Long userId, RoleName roleName, String actorEmail) {
        User user = findUser(userId);
        if (!roleNames(user).contains(roleName)) {
            addRole(user, findRole(roleName), actorId(actorEmail));
        }
        return toResponse(user);
    }

    /**
     * Removes a role. Idempotent like {@link #assignRole}.
     *
     * @throws ResponseStatusException 409 if this would remove the last {@code ROLE_PLATFORM_ADMIN}
     */
    @Transactional
    public UserRolesResponse revokeRole(Long userId, RoleName roleName, String actorEmail) {
        User user = findUser(userId);
        if (!roleNames(user).contains(roleName)) {
            return toResponse(user);
        }

        Role role;
        if (roleName == RoleName.ROLE_PLATFORM_ADMIN) {
            // Lock the admin role row so two concurrent demotions cannot both pass the count check.
            role = roleRepository.findByNameForUpdate(roleName).orElseThrow(() -> missingRole(roleName));
            if (authRepository.countByRoles_Name(RoleName.ROLE_PLATFORM_ADMIN) <= 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "The last platform admin cannot be removed or demoted");
            }
        } else {
            role = findRole(roleName);
        }

        user.getRoles().remove(role);
        authRepository.save(user);
        audit(actorId(actorEmail), user.getId(), roleName, RoleAuditLog.Action.REVOKED);
        return toResponse(user);
    }

    private void addRole(User user, Role role, Long actorId) {
        user.getRoles().add(role);
        authRepository.save(user);
        audit(actorId, user.getId(), role.getName(), RoleAuditLog.Action.ASSIGNED);
    }

    private void audit(Long actorId, Long targetUserId, RoleName roleName, RoleAuditLog.Action action) {
        roleAuditLogRepository.save(RoleAuditLog.builder()
                .actorUserId(actorId)
                .targetUserId(targetUserId)
                .roleName(roleName)
                .action(action)
                .build());
    }

    private User findUser(Long userId) {
        return authRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Role findRole(RoleName roleName) {
        return roleRepository.findByName(roleName).orElseThrow(() -> missingRole(roleName));
    }

    // Roles are seeded by migration, so a missing one is a server misconfiguration, not a client error.
    private static IllegalStateException missingRole(RoleName roleName) {
        return new IllegalStateException("Role " + roleName + " is not seeded");
    }

    private Long actorId(String actorEmail) {
        return actorEmail == null ? null
                : authRepository.findUserByEmailAndEnabled(actorEmail, Boolean.TRUE).map(User::getId).orElse(null);
    }

    private static UserRolesResponse toResponse(User user) {
        return new UserRolesResponse(user.getId(), user.getEmail(), roleNames(user));
    }
}
