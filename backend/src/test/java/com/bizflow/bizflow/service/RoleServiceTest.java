package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.UserRolesResponse;
import com.bizflow.bizflow.entity.auth.Role;
import com.bizflow.bizflow.entity.auth.RoleAuditLog;
import com.bizflow.bizflow.enums.RoleName;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.RoleAuditLogRepository;
import com.bizflow.bizflow.repository.RoleRepository;
import com.bizflow.bizflow.service.impl.RoleServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    private static final Long TARGET_ID = 5L;
    private static final Long ACTOR_ID = 1L;
    private static final String ACTOR_EMAIL = "admin@bizflow.com";

    private static final Role ADMIN = new Role(1L, RoleName.ROLE_PLATFORM_ADMIN);
    private static final Role MANAGER = new Role(2L, RoleName.ROLE_BUSINESS_MANAGER);
    private static final Role INVENTORY = new Role(3L, RoleName.ROLE_INVENTORY_MANAGER);

    @Mock private AuthRepository authRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private RoleAuditLogRepository roleAuditLogRepository;

    private RoleService service;

    @BeforeEach
    void setUp() {
        service = new RoleServiceImpl(authRepository, roleRepository, roleAuditLogRepository);
    }

    @Test
    void assignDefaultRole_Should_GiveBusinessManager_And_AuditAsSystem() {
        User user = user(TARGET_ID);
        when(roleRepository.findByName(RoleName.ROLE_BUSINESS_MANAGER)).thenReturn(Optional.of(MANAGER));

        service.assignDefaultRole(user);

        assertThat(user.getRoles()).containsExactly(MANAGER);
        verify(authRepository).save(user);
        RoleAuditLog log = capturedAudit();
        assertThat(log.getActorUserId()).isNull();
        assertThat(log.getTargetUserId()).isEqualTo(TARGET_ID);
        assertThat(log.getRoleName()).isEqualTo(RoleName.ROLE_BUSINESS_MANAGER);
        assertThat(log.getAction()).isEqualTo(RoleAuditLog.Action.ASSIGNED);
    }

    @Test
    void assignDefaultRole_Should_Fail_When_RoleNotSeeded() {
        when(roleRepository.findByName(RoleName.ROLE_BUSINESS_MANAGER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assignDefaultRole(user(TARGET_ID)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(roleAuditLogRepository);
    }

    @Test
    void assignRole_Should_AddRole_And_AuditWithActor() {
        User user = user(TARGET_ID, MANAGER);
        when(authRepository.findById(TARGET_ID)).thenReturn(Optional.of(user));
        when(roleRepository.findByName(RoleName.ROLE_INVENTORY_MANAGER)).thenReturn(Optional.of(INVENTORY));
        stubActor();

        UserRolesResponse response = service.assignRole(TARGET_ID, RoleName.ROLE_INVENTORY_MANAGER, ACTOR_EMAIL);

        assertThat(response.roles()).containsExactlyInAnyOrder(RoleName.ROLE_BUSINESS_MANAGER, RoleName.ROLE_INVENTORY_MANAGER);
        RoleAuditLog log = capturedAudit();
        assertThat(log.getActorUserId()).isEqualTo(ACTOR_ID);
        assertThat(log.getAction()).isEqualTo(RoleAuditLog.Action.ASSIGNED);
        assertThat(log.getRoleName()).isEqualTo(RoleName.ROLE_INVENTORY_MANAGER);
    }

    @Test
    void assignRole_Should_DoNothing_When_UserAlreadyHasRole() {
        when(authRepository.findById(TARGET_ID)).thenReturn(Optional.of(user(TARGET_ID, MANAGER)));

        UserRolesResponse response = service.assignRole(TARGET_ID, RoleName.ROLE_BUSINESS_MANAGER, ACTOR_EMAIL);

        assertThat(response.roles()).containsExactly(RoleName.ROLE_BUSINESS_MANAGER);
        verify(authRepository, never()).save(any());
        verifyNoInteractions(roleAuditLogRepository);
    }

    @Test
    void assignRole_Should_Throw404_When_UserDoesNotExist() {
        when(authRepository.findById(TARGET_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assignRole(TARGET_ID, RoleName.ROLE_INVENTORY_MANAGER, ACTOR_EMAIL))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void revokeRole_Should_RemoveRole_And_Audit() {
        User user = user(TARGET_ID, MANAGER, INVENTORY);
        when(authRepository.findById(TARGET_ID)).thenReturn(Optional.of(user));
        when(roleRepository.findByName(RoleName.ROLE_INVENTORY_MANAGER)).thenReturn(Optional.of(INVENTORY));
        stubActor();

        UserRolesResponse response = service.revokeRole(TARGET_ID, RoleName.ROLE_INVENTORY_MANAGER, ACTOR_EMAIL);

        assertThat(response.roles()).containsExactly(RoleName.ROLE_BUSINESS_MANAGER);
        RoleAuditLog log = capturedAudit();
        assertThat(log.getAction()).isEqualTo(RoleAuditLog.Action.REVOKED);
        assertThat(log.getActorUserId()).isEqualTo(ACTOR_ID);
    }

    @Test
    void revokeRole_Should_DoNothing_When_UserDoesNotHaveRole() {
        when(authRepository.findById(TARGET_ID)).thenReturn(Optional.of(user(TARGET_ID, MANAGER)));

        service.revokeRole(TARGET_ID, RoleName.ROLE_PLATFORM_ADMIN, ACTOR_EMAIL);

        verify(authRepository, never()).save(any());
        verifyNoInteractions(roleRepository, roleAuditLogRepository);
    }

    @Test
    void revokeRole_Should_Throw409_When_RemovingLastPlatformAdmin() {
        User user = user(TARGET_ID, ADMIN);
        when(authRepository.findById(TARGET_ID)).thenReturn(Optional.of(user));
        when(roleRepository.findByNameForUpdate(RoleName.ROLE_PLATFORM_ADMIN)).thenReturn(Optional.of(ADMIN));
        when(authRepository.countByRoles_Name(RoleName.ROLE_PLATFORM_ADMIN)).thenReturn(1L);

        assertThatThrownBy(() -> service.revokeRole(TARGET_ID, RoleName.ROLE_PLATFORM_ADMIN, ACTOR_EMAIL))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

        assertThat(user.getRoles()).containsExactly(ADMIN);
        verify(authRepository, never()).save(any());
        verifyNoInteractions(roleAuditLogRepository);
    }

    @Test
    void revokeRole_Should_AllowDemotingAdmin_When_AnotherAdminRemains() {
        User user = user(TARGET_ID, ADMIN);
        when(authRepository.findById(TARGET_ID)).thenReturn(Optional.of(user));
        when(roleRepository.findByNameForUpdate(RoleName.ROLE_PLATFORM_ADMIN)).thenReturn(Optional.of(ADMIN));
        when(authRepository.countByRoles_Name(RoleName.ROLE_PLATFORM_ADMIN)).thenReturn(2L);
        stubActor();

        UserRolesResponse response = service.revokeRole(TARGET_ID, RoleName.ROLE_PLATFORM_ADMIN, ACTOR_EMAIL);

        assertThat(response.roles()).isEmpty();
        assertThat(capturedAudit().getAction()).isEqualTo(RoleAuditLog.Action.REVOKED);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private void stubActor() {
        when(authRepository.findUserByEmailAndEnabled(ACTOR_EMAIL, Boolean.TRUE)).thenReturn(Optional.of(user(ACTOR_ID)));
    }

    private RoleAuditLog capturedAudit() {
        ArgumentCaptor<RoleAuditLog> captor = ArgumentCaptor.forClass(RoleAuditLog.class);
        verify(roleAuditLogRepository).save(captor.capture());
        return captor.getValue();
    }

    private static User user(Long id, Role... roles) {
        return User.builder().id(id).email("user" + id + "@bizflow.com")
                .roles(new HashSet<>(Set.of(roles))).build();
    }
}
