package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.ProcurementPurchase;
import com.bizflow.bizflow.dto.PurchaseRecord;
import com.bizflow.bizflow.dto.DailyConsumption;
import com.bizflow.bizflow.dto.ItemConsumptionTotal;
import com.bizflow.bizflow.dto.ItemUnitCost;
import com.bizflow.bizflow.dto.ItemUsageStats;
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
import java.util.Optional;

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

    /**
     * Stock receipts with a unit cost, received between {@code start} and {@code end} (inclusive),
     * as purchases worth {@code quantity × unit cost}.
     */
    @Query("""
        SELECT new com.bizflow.bizflow.dto.ProcurementPurchase(
                t.transactionDate, t.supplier, c.name, t.quantityChange * t.unitCost)
        FROM StockTransaction t
        JOIN t.item i
        LEFT JOIN i.category c
        WHERE t.businessId = :businessId
          AND t.type = com.bizflow.bizflow.enums.StockTransactionType.RECEIVE
          AND t.unitCost IS NOT NULL
          AND t.transactionDate BETWEEN :start AND :end
        """)
    List<ProcurementPurchase> findPurchases(@Param("businessId") Long businessId,
                                            @Param("start") LocalDate start,
                                            @Param("end") LocalDate end);

    /**
     * Stock receipts with a unit cost, received between {@code start} and {@code end} (inclusive), oldest first,
     * with the item and the person who recorded each one. itemId is optional.
     */
    @Query("""
        SELECT new com.bizflow.bizflow.dto.PurchaseRecord(
                t.id, i.id, i.name, i.unit, t.supplier, t.quantityChange, t.unitCost, t.transactionDate,
                s.firstName, s.lastName, u.email)
        FROM StockTransaction t
        JOIN t.item i
        LEFT JOIN User u ON u.id = t.userId
        LEFT JOIN Staff s ON s.userId = t.userId AND s.businessId = t.businessId
        WHERE t.businessId = :businessId
          AND t.type = com.bizflow.bizflow.enums.StockTransactionType.RECEIVE
          AND t.unitCost IS NOT NULL
          AND (:itemId IS NULL OR i.id = :itemId)
          AND t.transactionDate BETWEEN :start AND :end
        ORDER BY t.transactionDate, t.id
        """)
    List<PurchaseRecord> findPurchaseRecords(@Param("businessId") Long businessId,
                                             @Param("itemId") Long itemId,
                                             @Param("start") LocalDate start,
                                             @Param("end") LocalDate end);

    record PurchaseHistory(LocalDate targetDate, List<PurchaseRecord> purchases) {}

    /** Loads a business-owned receipt and its item's history through the receipt date. */
    default Optional<PurchaseHistory> findPurchaseHistory(long businessId, long transactionId, int lookbackDays) {
        return findPurchaseRecord(businessId, transactionId).map(purchase -> {
            LocalDate date = purchase.date();
            var purchases = findPurchaseRecords(businessId, purchase.itemId(), date.minusDays(lookbackDays), date);
            return new PurchaseHistory(date, purchases);
        });
    }

    /** One stock receipt with a unit cost, if it belongs to the business. */
    @Query("""
        SELECT new com.bizflow.bizflow.dto.PurchaseRecord(
                t.id, i.id, i.name, i.unit, t.supplier, t.quantityChange, t.unitCost, t.transactionDate,
                s.firstName, s.lastName, u.email)
        FROM StockTransaction t
        JOIN t.item i
        LEFT JOIN User u ON u.id = t.userId
        LEFT JOIN Staff s ON s.userId = t.userId AND s.businessId = t.businessId
        WHERE t.businessId = :businessId
          AND t.id = :transactionId
          AND t.type = com.bizflow.bizflow.enums.StockTransactionType.RECEIVE
          AND t.unitCost IS NOT NULL
        """)
    Optional<PurchaseRecord> findPurchaseRecord(@Param("businessId") Long businessId,
                                                @Param("transactionId") Long transactionId);

    /**
     * Per item with any stock movement up to {@code to}: quantity removed and number of removals on or after
     * {@code from}, and the date of its first movement ever.
     */
    @Query("""
        SELECT new com.bizflow.bizflow.dto.ItemUsageStats(
                t.item.id,
                SUM(CASE WHEN t.type = com.bizflow.bizflow.enums.StockTransactionType.REMOVE
                          AND t.transactionDate >= :from THEN -t.quantityChange ELSE 0 END),
                SUM(CASE WHEN t.type = com.bizflow.bizflow.enums.StockTransactionType.REMOVE
                          AND t.transactionDate >= :from THEN 1L ELSE 0L END),
                MIN(t.transactionDate))
        FROM StockTransaction t
        WHERE t.businessId = :businessId
          AND t.transactionDate <= :to
        GROUP BY t.item.id
        """)
    List<ItemUsageStats> usageStats(@Param("businessId") Long businessId,
                                    @Param("from") LocalDate from,
                                    @Param("to") LocalDate to);

    /** Stock receipts with a supplier, most recent first, for one business and item. */
    @Query("""
        SELECT t FROM StockTransaction t
        JOIN FETCH t.item
        WHERE t.businessId = :businessId
          AND (:itemId IS NULL OR t.item.id = :itemId)
          AND t.type = com.bizflow.bizflow.enums.StockTransactionType.RECEIVE
          AND t.supplier IS NOT NULL
          AND t.quantityChange > 0
          AND t.transactionDate BETWEEN :start AND :end
        ORDER BY t.transactionDate DESC, t.id DESC
        """)
    List<StockTransaction> findSupplierReceipts(@Param("businessId") Long businessId,
                                                 @Param("itemId") Long itemId,
                                                 @Param("start") LocalDate start,
                                                 @Param("end") LocalDate end);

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

    /**
     * Time-weighted average quantity on hand per item between the dates, inclusive. Each day counts the
     * balance at the end of that day (the last movement recorded that day), carried forward until the next
     * change; days before an item's first movement in the range count its balance from before the range.
     * Only items with a balance or movement are returned. itemId is optional.
     */
    @Query(nativeQuery = true, value = """
        WITH day_end AS (
            SELECT item_id, transaction_date AS d, quantity_after,
                   ROW_NUMBER() OVER (PARTITION BY item_id, transaction_date ORDER BY id DESC) AS rn
            FROM inventory_transactions
            WHERE business_id = :businessId
              AND transaction_date BETWEEN :from AND :to
              AND (:itemId IS NULL OR item_id = :itemId)
        ),
        changes AS (
            SELECT item_id, d, quantity_after,
                   LEAD(d) OVER (PARTITION BY item_id ORDER BY d) AS next_d
            FROM day_end
            WHERE rn = 1
        ),
        opening AS (
            SELECT item_id, quantity_after
            FROM (
                SELECT item_id, quantity_after,
                       ROW_NUMBER() OVER (PARTITION BY item_id ORDER BY transaction_date DESC, id DESC) AS rn
                FROM inventory_transactions
                WHERE business_id = :businessId
                  AND transaction_date < :from
                  AND (:itemId IS NULL OR item_id = :itemId)
            ) before_range
            WHERE rn = 1
        ),
        held AS (
            SELECT item_id,
                   MIN(d) AS first_d,
                   SUM(quantity_after * DATEDIFF(COALESCE(next_d, DATE_ADD(:to, INTERVAL 1 DAY)), d)) AS quantity_days
            FROM changes
            GROUP BY item_id
        ),
        items AS (
            SELECT item_id FROM opening
            UNION
            SELECT item_id FROM held
        )
        SELECT items.item_id AS itemId,
               (COALESCE(opening.quantity_after, 0)
                    * DATEDIFF(COALESCE(held.first_d, DATE_ADD(:to, INTERVAL 1 DAY)), :from)
                + COALESCE(held.quantity_days, 0))
               / (DATEDIFF(:to, :from) + 1) AS averageOnHand
        FROM items
        LEFT JOIN opening ON opening.item_id = items.item_id
        LEFT JOIN held ON held.item_id = items.item_id
        """)
    List<ItemAverageStock> averageOnHand(@Param("businessId") Long businessId,
                                         @Param("itemId") Long itemId,
                                         @Param("from") LocalDate from,
                                         @Param("to") LocalDate to);
}
