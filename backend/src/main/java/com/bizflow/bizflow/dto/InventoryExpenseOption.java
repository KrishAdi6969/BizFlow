package com.bizflow.bizflow.dto;

import java.math.BigDecimal;

/** Read-only inventory fields used when recording an expense. */
public record InventoryExpenseOption(Long id, String name, BigDecimal quantity) {
}
