package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Inventory;

public record InventoryItemResponse(
        Long id,
        String name,
        String sku,
        String description,
        Long categoryId,
        String categoryName,
        String unit,
        int quantity,
        int minLevel,
        boolean low
) {
    public static InventoryItemResponse from(Inventory i) {
        return new InventoryItemResponse(
                i.getId(),
                i.getName(),
                i.getSku(),
                i.getDescription(),
                i.getCategory() != null ? i.getCategory().getId() : null,
                i.getCategory() != null ? i.getCategory().getName() : null,
                i.getUnit(),
                i.getQuantity(),
                i.getMinLevel(),
                i.getQuantity() < i.getMinLevel()
        );
    }
}
