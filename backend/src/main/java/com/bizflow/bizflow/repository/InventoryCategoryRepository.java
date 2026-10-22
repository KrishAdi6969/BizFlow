package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.InventoryCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface InventoryCategoryRepository extends JpaRepository<InventoryCategory, Long> {
    List<InventoryCategory> findByBusinessIdOrderByName(Long businessId);
}
