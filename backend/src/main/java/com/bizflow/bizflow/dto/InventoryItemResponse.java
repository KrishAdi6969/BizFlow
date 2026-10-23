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
        // Safe null handling for low-stock comparison evaluation
        BigDecimal qty = i.getQuantity() != null ? i.getQuantity() : BigDecimal.ZERO;
        BigDecimal min = i.getMinLevel() != null ? i.getMinLevel() : BigDecimal.ZERO;
        boolean isLow = qty.compareTo(min) < 0;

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