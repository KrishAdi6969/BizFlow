package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.auth.RoleName;
import com.bizflow.bizflow.entity.auth.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AuthRepository extends JpaRepository<User, Long> {
    Optional<User> findUserByEmailAndEnabled(String email, Boolean enabled);

    // Case-insensitive so "Alice@x.com" and "alice@x.com" count as the same account.
    boolean existsByEmailIgnoreCase(String email);

    // Number of users holding the given role; used to protect the last platform admin.
    long countByRoles_Name(RoleName roleName);

    @Query("""
            SELECT s.businessId FROM User u
            INNER JOIN Staff s ON s.userId = u.id
            WHERE u.email = :email
            """)
    Long findBusinessIdByUserEmail(@Param("email") String email);
}
