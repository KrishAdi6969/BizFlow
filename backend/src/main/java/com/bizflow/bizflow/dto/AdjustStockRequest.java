package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.AdjustmentReason;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record AdjustStockRequest(
        @NotNull(message = "Counted quantity is required.")
        @DecimalMin(value = "0", message = "Counted quantity must be 0 or more.")
        @Digits(integer = 9, fraction = 3, message = "Counted quantity must have at most 9 whole digits and 3 decimal places.")
        BigDecimal countedQuantity,

        @NotNull(message = "Reason is required.")
        AdjustmentReason reason,

        @Size(max = 255, message = "Note must be at most 255 characters.")
        String note) {
}
