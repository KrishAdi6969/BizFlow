package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.StockTransactionType;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;

/** One row of inventory history, with the item and the person who recorded it resolved for display. */
public record StockHistoryEntry(
        Long id,
        Long itemId,
        String itemName,
        String sku,
        String unit,
        StockTransactionType type,
        BigDecimal quantityChange,
        BigDecimal quantityBefore,
        BigDecimal quantityAfter,
        String supplier,
        BigDecimal unitCost,
        String reason,
        String note,
        LocalDate transactionDate,
        Instant createdAt,
        String recordedBy
) {
    /** Used by the history query: takes the raw staff name and email and works out {@code recordedBy}. */
    public StockHistoryEntry(Long id, Long itemId, String itemName, String sku, String unit, StockTransactionType type,
                             BigDecimal quantityChange, BigDecimal quantityBefore, BigDecimal quantityAfter,
                             String supplier, BigDecimal unitCost, String reason, String note,
                             LocalDate transactionDate, Timestamp createdAt,
                             String firstName, String lastName, String email) {
        this(id, itemId, itemName, sku, unit, type, quantityChange, quantityBefore, quantityAfter, supplier, unitCost,
                reason, note, transactionDate, createdAt == null ? null : createdAt.toInstant(),
                displayName(firstName, lastName, email));
    }

    // Staff name when there is one, otherwise the login email
    private static String displayName(String firstName, String lastName, String email) {
        String name = (trim(firstName) + " " + trim(lastName)).trim();
        return name.isEmpty() ? email : name;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
