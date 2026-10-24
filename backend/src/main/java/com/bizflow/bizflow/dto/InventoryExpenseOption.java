package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.InventoryItem;
import java.math.BigDecimal;

public record InventoryExpenseOption(Long id, String name, BigDecimal quantity) {
    public static InventoryExpenseOption from(InventoryItem item) {
        return new InventoryExpenseOption(item.getId(), item.getName(), item.getQuantity());
    }
}
