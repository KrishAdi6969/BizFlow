package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateInventoryExpenseRequest(
        @NotNull(message = "Inventory item is required.")
        @Positive(message = "Inventory item ID must be positive.") Long inventoryItemId,
        @NotNull(message = "Unit cost is required.")
        @DecimalMin(value = "0", inclusive = false, message = "Unit cost must be positive.")
        @Digits(integer = 13, fraction = 2, message = "Unit cost must have at most 13 integer digits and two decimal places.")
        BigDecimal unitCost,
        @NotNull(message = "Purchase date is required.") LocalDate purchaseDate) {
}
