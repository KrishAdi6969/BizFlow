package com.bizflow.bizflow.entity.auth;

import com.bizflow.bizflow.enums.RoleName;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.sql.Timestamp;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String email;
    // Null for accounts created through Google sign-in until the user sets one via password reset.
    private String password;
    // Google's stable account id ("sub"), set once the account is linked to a Google sign-in.
    private String googleSub;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Boolean enabled;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Boolean accountLocked;

    @CreationTimestamp
    private Timestamp createdAt;

    @UpdateTimestamp
    private Timestamp updatedAt;

    // Copied into issued JWTs; incrementing it invalidates every access/refresh token issued earlier.
    @Builder.Default
    private int tokenVersion = 0;

    // Roles are few per user and needed on every login, so load them eagerly.
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    @Builder.Default
    private Set<Role> roles = new HashSet<>();

    public Set<RoleName> roleNames() {
        EnumSet<RoleName> names = EnumSet.noneOf(RoleName.class);
        for (Role role : getRoles()) {
            names.add(role.getName());
        }
        return names;
    }

    public boolean hasRole(RoleName requested) {
        return getRoles().stream().anyMatch(role -> role.matches(requested));
    }
}
