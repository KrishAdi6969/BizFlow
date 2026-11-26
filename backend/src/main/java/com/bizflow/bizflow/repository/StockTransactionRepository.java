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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
    @Query("""
        SELECT new com.bizflow.bizflow.dto.ItemConsumptionTotal(i.id, i.name, i.unit, SUM(-t.quantityChange))
        FROM StockTransaction t
        JOIN t.item i
        WHERE t.businessId = :businessId
          AND t.type = com.bizflow.bizflow.enums.StockTransactionType.REMOVE
          AND (:itemId IS NULL OR i.id = :itemId)
          AND t.transactionDate BETWEEN :from AND :to
        GROUP BY i.id, i.name, i.unit
        """)
    List<ItemConsumptionTotal> sumConsumedByItem(@Param("businessId") Long businessId,
                                                 @Param("itemId") Long itemId,
                                                 @Param("from") LocalDate from,
                                                 @Param("to") LocalDate to);

    /** Stock removed per day for one item between the dates, inclusive, oldest first. */
    @Query("""
        SELECT new com.bizflow.bizflow.dto.DailyConsumption(t.transactionDate, SUM(-t.quantityChange))
        FROM StockTransaction t
        WHERE t.businessId = :businessId
          AND t.item.id = :itemId
          AND t.type = com.bizflow.bizflow.enums.StockTransactionType.REMOVE
          AND t.transactionDate BETWEEN :from AND :to
        GROUP BY t.transactionDate
        ORDER BY t.transactionDate
        """)
    List<DailyConsumption> dailyConsumed(@Param("businessId") Long businessId,
                                         @Param("itemId") Long itemId,
                                         @Param("from") LocalDate from,
                                         @Param("to") LocalDate to);

    /** Every receipt that recorded a cost, newest first within each item. */
    @Query("""
        SELECT new com.bizflow.bizflow.dto.ItemUnitCost(t.item.id, t.unitCost)
        FROM StockTransaction t
        WHERE t.businessId = :businessId
          AND t.type = com.bizflow.bizflow.enums.StockTransactionType.RECEIVE
          AND t.unitCost IS NOT NULL
        ORDER BY t.item.id, t.transactionDate DESC, t.id DESC
        """)
    List<ItemUnitCost> findReceiptCostsNewestFirst(@Param("businessId") Long businessId);

    /** Unit cost of each item's most recent receipt (by transaction date) that recorded a cost. */
    default List<ItemUnitCost> latestUnitCosts(Long businessId) {
        Map<Long, ItemUnitCost> latest = new LinkedHashMap<>();
        for (ItemUnitCost cost : findReceiptCostsNewestFirst(businessId)) {
            latest.putIfAbsent(cost.itemId(), cost);
        }
        return List.copyOf(latest.values());
    }
}
