package com.bizflow.bizflow.entity.auth;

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

    public enum Action { ASSIGNED, REVOKED }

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
}
