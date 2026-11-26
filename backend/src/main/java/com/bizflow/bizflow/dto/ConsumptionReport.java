package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.ConsumptionGrouping;

import java.time.LocalDate;
import java.util.List;

/**
 * Stock consumption for a period, compared with the previous period of the same length.
 * Items are ranked highest turnover first and capped (see {@code itemCount} for how many there were in all).
 * The series is only filled when a single item was requested, since quantities in different units can't be added.
 */
public record ConsumptionReport(
        LocalDate from,
        LocalDate to,
        LocalDate previousFrom,
        LocalDate previousTo,
        ConsumptionGrouping groupBy,
        List<ItemConsumption> items,
        int itemCount,
        List<ConsumptionPoint> series
) {
}
