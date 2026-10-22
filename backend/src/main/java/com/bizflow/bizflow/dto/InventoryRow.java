package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Inventory;

public record InventoryRow(
        Long itemId,
        String name,
        String unit,
        int quantity,
        boolean low
) {
    public static InventoryRow from(Inventory i) {
        return new InventoryRow(
                i.getId(),
                i.getName(),
                i.getUnit(),
                i.getQuantity(),
                i.getQuantity() < i.getMinLevel()
        );
    }
}