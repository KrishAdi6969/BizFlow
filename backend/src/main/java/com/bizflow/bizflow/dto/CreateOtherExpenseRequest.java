package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateOtherExpenseRequest(
        @NotBlank(message = "Category is required.")
        @Size(max = 255, message = "Category must be at most 255 characters.") String name,
        @NotBlank(message = "Description is required.")
        @Size(max = 255, message = "Description must be at most 255 characters.") String description,
        @NotNull(message = "Amount is required.")
        @DecimalMin(value = "0", inclusive = false, message = "Amount must be greater than zero.")
        @Digits(integer = 13, fraction = 2, message = "Amount must have at most 13 integer digits and two decimal places.")
        BigDecimal amount,
        @NotNull(message = "Date is required.") LocalDate expenseDate) {

    public CreateOtherExpenseRequest {
        name = name == null ? null : name.strip();
        description = description == null ? null : description.strip();
    }
}
