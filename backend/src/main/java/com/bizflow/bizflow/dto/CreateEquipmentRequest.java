package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateEquipmentRequest(
        @NotBlank(message = "Name is required.")
        @Size(max = 50, message = "Name must be at most 50 characters.") String name,
        @NotBlank(message = "Company is required.")
        @Size(max = 255, message = "Company must be at most 255 characters.") String company,
        @NotNull(message = "Cost is required.")
        @DecimalMin(value = "0", inclusive = false, message = "Cost must be greater than zero.")
        @Digits(integer = 13, fraction = 2, message = "Cost must have at most 13 integer digits and two decimal places.")
        BigDecimal cost) {

    public CreateEquipmentRequest {
        name = name == null ? null : name.strip();
        company = company == null ? null : company.strip();
    }
}
