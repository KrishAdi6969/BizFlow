package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Inventory;
import java.math.BigDecimal;

public record InventoryRow(
        Long itemId,
        String name,
        String sku,
        String unit,
        BigDecimal quantity,
        boolean low
) {
    public static InventoryRow from(Inventory i) {
        BigDecimal qty = i.quantityOrZero();

        boolean isLow = i.belowMinimumLevel();

        return new InventoryRow(
                i.getId(),
                i.getName(),
                i.getSku(),
                i.getUnit(),
                qty,
                isLow
        );
    }
}