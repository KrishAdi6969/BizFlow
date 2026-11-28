package com.bizflow.bizflow.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Quantity of one item consumed on one day (positive). Days with no consumption are not returned. */
public record DailyConsumption(LocalDate date, BigDecimal total) {
}
