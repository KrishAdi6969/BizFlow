package com.bizflow.bizflow.enums;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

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
    ROLE_INVENTORY_MANAGER;

    private static final Map<String, RoleName> BY_AUTHORITY =
            Arrays.stream(values()).collect(Collectors.toUnmodifiableMap(RoleName::name, Function.identity()));

    /** Returns null for authorities that are not a BizFlow role. */
    public static RoleName fromAuthority(String authority) {
        return authority == null ? null : BY_AUTHORITY.get(authority);
    }
}
