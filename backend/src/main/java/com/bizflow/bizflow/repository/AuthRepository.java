package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.enums.RoleName;
import com.bizflow.bizflow.entity.auth.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AuthRepository extends JpaRepository<User, Long> {
    Optional<User> findUserByEmailAndEnabled(String email, Boolean enabled);

    Optional<User> findByGoogleSub(String googleSub);

    Optional<User> findByEmailIgnoreCase(String email);

    // Case-insensitive so "Alice@x.com" and "alice@x.com" count as the same account.
    boolean existsByEmailIgnoreCase(String email);

    // Number of users holding the given role; used to protect the last platform admin.
    long countByRoles_Name(RoleName roleName);

    // Current token version of an active user; empty if the user is gone or disabled.
    @Query("SELECT u.tokenVersion FROM User u WHERE u.email = :email AND u.enabled = true")
    Optional<Integer> findTokenVersionByEmail(@Param("email") String email);

    @Query("""
            SELECT s.businessId FROM User u
            INNER JOIN Staff s ON s.userId = u.id
            WHERE u.email = :email
            """)
    Long findBusinessIdByUserEmail(@Param("email") String email);

    @Query("""
            SELECT u.id FROM User u
            WHERE u.email = :email AND u.enabled = true AND EXISTS (
                SELECT s.id FROM Staff s WHERE s.userId = u.id AND s.businessId = :businessId
            )
            """)
    Optional<Long> findUserIdByEmailAndBusinessId(@Param("email") String email,
                                                 @Param("businessId") long businessId);
}
