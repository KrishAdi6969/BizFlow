package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.entity.ExpenseCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;

public record ExpenseResponse(Long id, ExpenseCategory category, String name, String description,
                              Long inventoryItemId, Long equipmentId, BigDecimal quantity,
                              BigDecimal unitCost, BigDecimal amount, LocalDate expenseDate,
                              String month, Instant createdAt, Long userId) {
    public static ExpenseResponse from(Expense expense) {
        return new ExpenseResponse(expense.getId(), expense.getCategory(), expense.getName(),
                expense.getDescription(), expense.getInventoryItemId(), expense.getEquipmentId(),
                expense.getQuantity(), expense.getUnitCost(), expense.getAmount(), expense.getExpenseDate(),
                YearMonth.from(expense.getExpenseDate()).toString(), expense.getCreatedAt().toInstant(), expense.getUserId());
    }
}
