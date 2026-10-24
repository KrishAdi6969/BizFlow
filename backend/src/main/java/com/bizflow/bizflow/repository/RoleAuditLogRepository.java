package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.auth.RoleAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;


@Repository
public interface RoleAuditLogRepository extends JpaRepository<RoleAuditLog, Long> {
}
