package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    @Query("""
        SELECT i FROM Inventory i
        WHERE i.businessId = :businessId
          AND (:q IS NULL OR LOWER(i.name) LIKE LOWER(CONCAT('%', :q, '%')))
          AND (:categoryId IS NULL OR i.category.id = :categoryId)
          AND (:lowOnly = false OR i.quantity < i.minLevel)
        ORDER BY i.name
        """)
    List<Inventory> search(@Param("businessId") Long businessId,
                               @Param("q") String q,
                               @Param("lowOnly") boolean lowOnly,
                               @Param("categoryId") Long categoryId);
}