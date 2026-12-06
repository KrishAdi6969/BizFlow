package com.bizflow.bizflow.service.authentication;

import com.bizflow.bizflow.dto.UserRolesResponse;
import com.bizflow.bizflow.entity.auth.Role;
import com.bizflow.bizflow.entity.auth.RoleAuditLog;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.RoleName;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.RoleAuditLogRepository;
import com.bizflow.bizflow.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

@Service("roleServiceImpl")
@RequiredArgsConstructor
/** Manages role assignments and records each change in the same transaction. */
public class RoleService {
    public static Set<RoleName> roleNames(User user) {
        return user.roleNames();
    }


    private final AuthRepository authRepository;
    private final RoleRepository roleRepository;
    private final RoleAuditLogRepository roleAuditLogRepository;

    /** Assigns the default role on registration, recorded as a system change. */
    @Transactional
    public void assignDefaultRole(User user) {
        addRole(user, findRole(RoleName.ROLE_BUSINESS_MANAGER), null);
    }

    @Transactional(readOnly = true)
    public UserRolesResponse getRoles(Long userId) {
        return toResponse(findUser(userId));
    }

    @Transactional
    public UserRolesResponse assignRole(Long userId, RoleName roleName, String actorEmail) {
        User user = findUser(userId);
        if (!user.hasRole(roleName)) {
            addRole(user, findRole(roleName), actorId(actorEmail));
        }
        return toResponse(user);
    }

    @Transactional
    public UserRolesResponse revokeRole(Long userId, RoleName roleName, String actorEmail) {
        User user = findUser(userId);
        if (!user.hasRole(roleName)) {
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
        RoleAuditLog record = RoleAuditLog.forChange(actorId, targetUserId, roleName, action);
        roleAuditLogRepository.save(record);
    }

    private User findUser(Long userId) {
        var existingUser = authRepository.findById(userId);
        return existingUser.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Role findRole(RoleName roleName) {
        return roleRepository.findByName(roleName).orElseThrow(() -> missingRole(roleName));
    }

    // Roles are seeded by migration, so a missing one is a server misconfiguration, not a client error.
    private static IllegalStateException missingRole(RoleName roleName) {
        return new IllegalStateException("Role " + roleName + " is not seeded");
    }

    private Long actorId(String actorEmail) {
        if (actorEmail == null) {
            return null;
        }
        var activeActor = authRepository.findUserByEmailAndEnabled(actorEmail, Boolean.TRUE);
        return activeActor.map(User::getId).orElse(null);
    }

    private static UserRolesResponse toResponse(User user) {
        return new UserRolesResponse(user.getId(), user.getEmail(), user.roleNames());
    }
}
