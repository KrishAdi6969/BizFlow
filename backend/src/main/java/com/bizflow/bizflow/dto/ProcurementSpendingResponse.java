package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.SpendingGroupBy;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Procurement spending for a date range, compared with the previous period of the same length.
 *
 * @param changePercent  percent change from {@code previousTotal} to {@code total}; null when there was no prior spend
 * @param purchaseCount  number of stock receipts in the period
 * @param series         spend per day / week / month, every bucket in the range included (zero when nothing was bought)
 * @param suppliers      spend per supplier, highest first
 * @param categories     spend per inventory category, highest first
 */
@Builder
public record ProcurementSpendingResponse(
        LocalDate start,
        LocalDate end,
        LocalDate previousStart,
        LocalDate previousEnd,
        SpendingGroupBy groupBy,
        BigDecimal total,
        BigDecimal previousTotal,
        BigDecimal changePercent,
        int purchaseCount,
        List<Bucket> series,
        List<Breakdown> suppliers,
        List<Breakdown> categories
) {
    /** Spend for the bucket starting on {@code periodStart} (the day, the Monday, or the 1st of the month). */
    public record Bucket(LocalDate periodStart, BigDecimal total) {
    }

    /**
     * @param share          fraction of the period total, 0–1
     * @param changePercent  vs. the previous period; null when there was no prior spend
     */
    public record Breakdown(String name, BigDecimal total, BigDecimal previousTotal, BigDecimal share,
                            BigDecimal changePercent) {
    }
}
