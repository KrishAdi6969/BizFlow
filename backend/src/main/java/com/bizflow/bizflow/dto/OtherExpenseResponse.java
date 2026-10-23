package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Expense;

import java.math.BigDecimal;
import java.time.LocalDate;

public record OtherExpenseResponse(Long id, String category, String name, String description,
                                   BigDecimal amount, LocalDate expenseDate, Long userId) {
    public static OtherExpenseResponse from(Expense expense) {
        return new OtherExpenseResponse(expense.getId(), expense.getCategory().name(), expense.getName(),
                expense.getDescription(), expense.getAmount(), expense.getExpenseDate(), expense.getUserId());
    }
}
