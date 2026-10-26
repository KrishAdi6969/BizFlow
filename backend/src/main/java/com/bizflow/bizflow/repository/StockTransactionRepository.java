package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.StockHistoryEntry;
import com.bizflow.bizflow.entity.StockTransaction;
import com.bizflow.bizflow.enums.StockTransactionType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StockTransactionRepository extends JpaRepository<StockTransaction, Long> {

    /** Newest first; itemId and type are optional filters. */
    @Query("""
        SELECT new com.bizflow.bizflow.dto.StockHistoryEntry(
                t.id, i.id, i.name, i.sku, i.unit, t.type, t.quantityChange, t.quantityBefore, t.quantityAfter,
                t.supplier, t.unitCost, t.reason, t.note, t.transactionDate, t.createdAt,
                s.firstName, s.lastName, u.email)
        FROM StockTransaction t
        JOIN t.item i
        JOIN User u ON u.id = t.userId
        LEFT JOIN Staff s ON s.userId = t.userId AND s.businessId = t.businessId
        WHERE t.businessId = :businessId
          AND (:itemId IS NULL OR i.id = :itemId)
          AND (:type IS NULL OR t.type = :type)
        ORDER BY t.createdAt DESC, t.id DESC
        """)
    List<StockHistoryEntry> findHistory(@Param("businessId") Long businessId,
                                        @Param("itemId") Long itemId,
                                        @Param("type") StockTransactionType type,
                                        Pageable pageable);
}
