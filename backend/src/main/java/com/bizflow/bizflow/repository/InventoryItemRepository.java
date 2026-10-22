package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.InventoryItem;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface InventoryItemRepository extends Repository<InventoryItem, Long> {
    List<InventoryItem> findByBusinessIdOrderByNameAscIdAsc(Long businessId);
    Optional<InventoryItem> findByIdAndBusinessId(Long id, Long businessId);
}
