package com.bizflow.bizflow.entity.auth;

/**
 * Roles seeded by the {@code seed-roles} changeset. Names match {@code roles.name} exactly,
 * so they can be used directly as Spring Security authorities.
 */
public enum RoleName {
    /** Full access; meant for the client operating the platform. */
    ROLE_PLATFORM_ADMIN,
    /** Assigned automatically on registration. */
    ROLE_BUSINESS_MANAGER,
    /** Assigned to users a Business Manager invites. */
    ROLE_INVENTORY_MANAGER
}
