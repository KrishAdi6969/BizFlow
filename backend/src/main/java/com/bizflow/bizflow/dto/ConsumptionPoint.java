package com.bizflow.bizflow.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Quantity consumed in one bucket of the series; start and end are inclusive and stay inside the requested range. */
public record ConsumptionPoint(LocalDate start, LocalDate end, BigDecimal quantity) {
}
