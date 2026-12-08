package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.AlertRead;
import com.bizflow.bizflow.entity.AlertReadId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AlertReadRepository extends JpaRepository<AlertRead, AlertReadId> {
}
