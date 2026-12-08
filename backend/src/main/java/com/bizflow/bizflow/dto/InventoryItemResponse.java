package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Inventory;
import java.math.BigDecimal;

public record InventoryItemResponse(
        Long id,
        String name,
        String sku,
        String description,
        Long categoryId,
        String categoryName,
        String unit,
        BigDecimal quantity,
        BigDecimal minLevel,
        boolean low
) {
    public static InventoryItemResponse from(Inventory i) {
        BigDecimal qty = i.quantityOrZero();
        BigDecimal min = i.minimumLevelOrZero();
        boolean isLow = i.belowMinimumLevel();

        return new InventoryItemResponse(
                i.getId(),
                i.getName(),
                i.getSku(),
                i.getDescription(),
                i.getCategory() != null ? i.getCategory().getId() : null,
                i.getCategory() != null ? i.getCategory().getName() : null,
                i.getUnit(),
                qty,
                min,
                isLow
        );
    }
}