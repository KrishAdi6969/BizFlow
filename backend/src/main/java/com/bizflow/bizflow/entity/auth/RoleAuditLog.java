package com.bizflow.bizflow.entity.auth;

import com.bizflow.bizflow.enums.RoleName;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.sql.Timestamp;

/**
 * One row per role assignment change. {@code actorUserId} is null when the system made the change
 * (e.g. the default role given on registration).
 */
@Entity
@Table(name = "role_audit_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long actorUserId;
    private Long targetUserId;

    @Enumerated(EnumType.STRING)
    private RoleName roleName;

    @Enumerated(EnumType.STRING)
    private Action action;

    @CreationTimestamp
    private Timestamp createdAt;


    public static RoleAuditLog forChange(Long actorId, Long targetUserId, RoleName role, Action action) {
        return RoleAuditLog.builder().actorUserId(actorId).targetUserId(targetUserId)
                .roleName(role).action(action).build();
    }

    public enum Action { ASSIGNED, REVOKED }
}
