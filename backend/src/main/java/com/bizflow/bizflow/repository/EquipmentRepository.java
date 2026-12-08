package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.Equipment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {
    Optional<Equipment> findByIdAndBusinessId(Long id, Long businessId);
    List<Equipment> findByBusinessIdOrderByCreatedAtDescIdDesc(Long businessId);
}
