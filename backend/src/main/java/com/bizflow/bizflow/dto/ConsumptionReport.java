package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.ConsumptionGrouping;

import java.time.LocalDate;
import java.util.List;

/**
 * Stock consumption for a period, compared with the previous period of the same length.
 * Items are ranked highest consumption first (by value, then quantity). The series is only
 * filled when a single item was requested, since quantities in different units can't be added.
 */
public record ConsumptionReport(
        LocalDate from,
        LocalDate to,
        LocalDate previousFrom,
        LocalDate previousTo,
        ConsumptionGrouping groupBy,
        List<ItemConsumption> items,
        List<ConsumptionPoint> series
) {
}
