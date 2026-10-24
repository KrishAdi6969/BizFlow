package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.auth.Role;
import com.bizflow.bizflow.entity.auth.RoleName;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(RoleName name);

    /**
     * Same as {@link #findByName} but takes a row lock, so concurrent changes to the same role
     * (e.g. two admins demoting each other) run one after the other.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Role r WHERE r.name = :name")
    Optional<Role> findByNameForUpdate(@Param("name") RoleName name);
}
