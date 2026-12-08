package com.bizflow.bizflow.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record UpdateRepairDateRequest(@NotNull(message = "Repair date is required.") LocalDate repairDate) {
}
