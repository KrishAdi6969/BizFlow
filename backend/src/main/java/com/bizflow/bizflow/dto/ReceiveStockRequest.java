package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReceiveStockRequest(
        @NotNull(message = "Quantity received is required.")
        @DecimalMin(value = "0", inclusive = false, message = "Quantity received must be greater than zero.")
        @Digits(integer = 9, fraction = 3, message = "Quantity received must have at most 9 whole digits and 3 decimal places.")
        BigDecimal quantity,

        @Size(max = 100, message = "Supplier must be at most 100 characters.")
        String supplier,

        @NotNull(message = "Date is required.")
        @PastOrPresent(message = "Date cannot be in the future.")
        LocalDate transactionDate,

        @NotNull(message = "Cost per unit is required.")
        @DecimalMin(value = "0", message = "Cost per unit must be 0 or more.")
        @Digits(integer = 13, fraction = 2, message = "Cost per unit must have at most 13 whole digits and 2 decimal places.")
        BigDecimal unitCost) {
}
