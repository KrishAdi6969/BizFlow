package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record InventoryItemRequest(
        @NotBlank(message = "Item name is required")
        @Size(max = 100) String name,

        @Size(max = 50) String sku,

        @NotNull(message = "Category is required") Long categoryId,

        @NotBlank(message = "Unit is required")
        @Size(max = 10) String unit,

        // Changed type to BigDecimal and updated validator to @DecimalMin
        @DecimalMin(value = "0.0", message = "Must be 0 or more") BigDecimal quantity,

        @NotNull(message = "Min. level is required")
        @DecimalMin(value = "0.0", message = "Must be 0 or more") BigDecimal minLevel,

        String description
) {}