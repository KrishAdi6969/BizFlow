package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.ExpenseCategory;

import java.math.BigDecimal;

/** Read-only total for one expense category, returned by the monthly aggregate query. */
public record CategoryDto(String category, BigDecimal total) {
    public CategoryDto(ExpenseCategory category, BigDecimal total) {
        this(category.name(), total);
    }

    public BigDecimal totalOrZero() {
        return total == null ? BigDecimal.ZERO : total;
    }
}
