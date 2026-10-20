package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.Equipment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {
    List<Equipment> findByBusinessIdOrderByCreatedAtDescIdDesc(Long businessId);
}
