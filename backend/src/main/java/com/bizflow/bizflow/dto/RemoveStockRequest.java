package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.RemovalReason;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record RemoveStockRequest(
        @NotNull(message = "Quantity removed is required.")
        @DecimalMin(value = "0", inclusive = false, message = "Quantity removed must be greater than zero.")
        @Digits(integer = 9, fraction = 3, message = "Quantity removed must have at most 9 whole digits and 3 decimal places.")
        BigDecimal quantity,

        @NotNull(message = "Reason is required.")
        RemovalReason reason,

        @Size(max = 255, message = "Note must be at most 255 characters.")
        String note) {
}
