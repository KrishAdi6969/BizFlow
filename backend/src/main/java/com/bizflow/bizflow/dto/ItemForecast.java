package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.ForecastStatus;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * When one item is expected to run out.
 *
 * @param onHand           quantity in stock now
 * @param dailyUsage       average quantity used per day over the history window; null with insufficient data
 * @param daysLeft         onHand / dailyUsage, one decimal; null when it cannot be estimated or is not being used
 * @param depletionDate    estimated date the item runs out; null when {@code daysLeft} is null
 * @param atRisk           out of stock, or expected to run out within the warning period
 * @param suggestedReorder for items at risk: quantity that covers the warning period and keeps the minimum level;
 *                         null otherwise
 * @param historyDays      days of history the daily usage is averaged over
 * @param removals         removals recorded in that history
 */
@Builder
public record ItemForecast(
        Long itemId,
        String name,
        String sku,
        String unit,
        BigDecimal onHand,
        BigDecimal minLevel,
        BigDecimal dailyUsage,
        BigDecimal daysLeft,
        LocalDate depletionDate,
        ForecastStatus status,
        boolean atRisk,
        BigDecimal suggestedReorder,
        int historyDays,
        long removals
) {
}
