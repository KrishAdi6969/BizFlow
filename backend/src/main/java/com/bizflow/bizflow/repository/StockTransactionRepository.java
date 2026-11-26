package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.DailyConsumption;
import com.bizflow.bizflow.dto.ItemConsumptionTotal;
import com.bizflow.bizflow.dto.ItemUnitCost;
import com.bizflow.bizflow.dto.StockHistoryEntry;
import com.bizflow.bizflow.entity.StockTransaction;
import com.bizflow.bizflow.enums.StockTransactionType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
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

    /** Stock removed (used, wasted or sold) per item between the dates, inclusive. itemId is optional. */
    default List<ItemConsumptionTotal> sumConsumedByItem(Long businessId, Long itemId, LocalDate from, LocalDate to) {
        return List.of();
    }

    /** Stock removed per day for one item between the dates, inclusive, oldest first. */
    default List<DailyConsumption> dailyConsumed(Long businessId, Long itemId, LocalDate from, LocalDate to) {
        return List.of();
    }

    /** Unit cost of each item's most recent receipt that recorded a cost. */
    default List<ItemUnitCost> latestUnitCosts(Long businessId) {
        return List.of();
    }
}
