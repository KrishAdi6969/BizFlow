package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InventoryItemRequest(
        @NotBlank(message = "Item name is required")
        @Size(max = 100) String name,

        @Size(max = 50) String sku,

        @NotNull(message = "Category is required") Long categoryId,

        @NotBlank(message = "Unit is required")
        @Size(max = 10) String unit,

        // Opening quantity: used on create only, ignored on edit
        @Min(value = 0, message = "Must be 0 or more") Integer quantity,

        @NotNull(message = "Min. level is required")
        @Min(value = 0, message = "Must be 0 or more") Integer minLevel,

        String description
) {}
