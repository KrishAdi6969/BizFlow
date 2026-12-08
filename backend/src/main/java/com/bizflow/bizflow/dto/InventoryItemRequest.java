package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * SKU is the pack size as a number (1 for a 1 kg bag of rice), unit is what it is measured in (kg),
 * and quantity is how many of those packs are in stock (10 bags).
 */
public record InventoryItemRequest(
        @NotBlank(message = "Item name is required")
        @Size(max = 100) String name,

        @NotNull(message = "SKU is required")
        @DecimalMin(value = "0", inclusive = false, message = "SKU must be greater than 0")
        @Digits(integer = 9, fraction = 3, message = "SKU must have at most 9 whole digits and 3 decimal places")
        BigDecimal sku,

        @NotNull(message = "Category is required") Long categoryId,

        @NotBlank(message = "Unit is required")
        @Size(max = 10) String unit,

        // Opening quantity, used on create only
        @DecimalMin(value = "0.0", message = "Must be 0 or more")
        @Digits(integer = 9, fraction = 0, message = "Must be a whole number of items")
        BigDecimal quantity,

        @NotNull(message = "Min. level is required")
        @DecimalMin(value = "0.0", message = "Must be 0 or more")
        @Digits(integer = 9, fraction = 0, message = "Must be a whole number of items")
        BigDecimal minLevel,

        String description
) {}
