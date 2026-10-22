package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateMaintenanceExpenseRequest(
        @NotNull(message = "Equipment is required.")
        @Positive(message = "Equipment ID must be positive.") Long equipmentId,
        @NotNull(message = "Repair date is required.") LocalDate repairDate,
        @NotNull(message = "Amount is required.")
        @DecimalMin(value = "0", inclusive = false, message = "Amount must be positive.")
        @Digits(integer = 13, fraction = 2, message = "Amount must have at most 13 integer digits and two decimal places.")
        BigDecimal amount,
        @NotBlank(message = "Description is required.")
        @Size(max = 255, message = "Description must be at most 255 characters.") String description) {
    public CreateMaintenanceExpenseRequest {
        description = description == null ? null : description.strip();
    }
}
