package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.StockTransaction;
import com.bizflow.bizflow.enums.StockTransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record StockTransactionResponse(
        Long id,
        Long itemId,
        String itemName,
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
        Long userId,
        Instant createdAt
) {
    public static StockTransactionResponse from(StockTransaction t) {
        return new StockTransactionResponse(
                t.getId(),
                t.getItem().getId(),
                t.getItem().getName(),
                t.getItem().getUnit(),
                t.getType(),
                t.getQuantityChange(),
                t.getQuantityBefore(),
                t.getQuantityAfter(),
                t.getSupplier(),
                t.getUnitCost(),
                t.getReason(),
                t.getNote(),
                t.getTransactionDate(),
                t.getUserId(),
                t.getCreatedAt() == null ? null : t.getCreatedAt().toInstant());
    }
}
