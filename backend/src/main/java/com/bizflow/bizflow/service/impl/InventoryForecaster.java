package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.ItemForecast;
import com.bizflow.bizflow.dto.ItemUsageStats;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.enums.ForecastStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Estimates when each item runs out from its stock on hand and its historical consumption.
 *
 * <p>Daily usage is the quantity removed (used, wasted or sold) over the last {@value #LOOKBACK_DAYS} days, or
 * since the item's first recorded stock movement if that is more recent, divided by that number of days.
 * The estimated depletion date is today plus {@code on hand / daily usage} days.
 *
 * <p>An item has insufficient data when its history is shorter than {@value #MIN_HISTORY_DAYS} days, or fewer than
 * {@value #MIN_REMOVALS} removals were recorded in it: there is no reliable usage rate to project. An item with
 * enough history but no removals is {@link ForecastStatus#NOT_USED} and is not expected to run out.
 */
final class InventoryForecaster {
    static final int LOOKBACK_DAYS = 90;
    static final int MIN_HISTORY_DAYS = 7;
    static final int MIN_REMOVALS = 3;

    private static final Comparator<ItemForecast> MOST_URGENT_FIRST =
            Comparator.comparing((ItemForecast f) -> f.status().ordinal())
                    .thenComparing(ItemForecast::daysLeft, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(ItemForecast::name, String.CASE_INSENSITIVE_ORDER);

    private InventoryForecaster() {
    }

    /** Start of the look-back window ending {@code today}. */
    static LocalDate lookbackStart(LocalDate today) {
        return today.minusDays(LOOKBACK_DAYS - 1L);
    }

    /**
     * @param stats usage per item, from {@link #lookbackStart(LocalDate)} to {@code today}; items without movements
     *              may be missing
     * @return a forecast for every item, most urgent first
     */
    static List<ItemForecast> forecast(List<Inventory> items, Map<Long, ItemUsageStats> stats, LocalDate today,
                                       int horizonDays) {
        return items.stream()
                .map(item -> forecast(item, stats.get(item.getId()), today, horizonDays))
                .sorted(MOST_URGENT_FIRST)
                .toList();
    }

    static ItemForecast forecast(Inventory item, ItemUsageStats usage, LocalDate today, int horizonDays) {
        BigDecimal onHand = orZero(item.getQuantity());
        BigDecimal minLevel = orZero(item.getMinLevel());

        LocalDate windowStart = lookbackStart(today);
        if (usage != null && usage.firstMovement() != null && usage.firstMovement().isAfter(windowStart)) {
            windowStart = usage.firstMovement();
        }
        int historyDays = usage == null || usage.firstMovement() == null
                ? 0 : (int) ChronoUnit.DAYS.between(windowStart, today) + 1;
        long removals = usage == null || usage.removals() == null ? 0 : usage.removals();
        BigDecimal consumed = usage == null || usage.consumed() == null ? BigDecimal.ZERO : usage.consumed();

        boolean enoughHistory = historyDays >= MIN_HISTORY_DAYS;
        BigDecimal dailyUsage = null;
        if (enoughHistory && (removals >= MIN_REMOVALS || removals == 0)) {
            dailyUsage = consumed.divide(BigDecimal.valueOf(historyDays), 3, RoundingMode.HALF_UP);
        }

        ForecastStatus status;
        BigDecimal daysLeft = null;
        LocalDate depletionDate = null;
        if (onHand.signum() <= 0) {
            status = ForecastStatus.OUT_OF_STOCK;
            daysLeft = BigDecimal.ZERO.setScale(1);
            depletionDate = today;
        } else if (dailyUsage == null) {
            status = ForecastStatus.INSUFFICIENT_DATA;
        } else if (dailyUsage.signum() == 0) {
            status = ForecastStatus.NOT_USED;
        } else {
            daysLeft = onHand.divide(dailyUsage, 1, RoundingMode.DOWN);
            depletionDate = today.plusDays(daysLeft.longValue());
            status = daysLeft.compareTo(BigDecimal.valueOf(horizonDays)) <= 0
                    ? ForecastStatus.RUNS_OUT_SOON : ForecastStatus.OK;
        }

        boolean atRisk = status == ForecastStatus.OUT_OF_STOCK || status == ForecastStatus.RUNS_OUT_SOON;
        return new ItemForecast(item.getId(), item.getName(), item.getSku(), item.getUnit(), onHand, minLevel,
                dailyUsage == null ? null : dailyUsage.setScale(2, RoundingMode.HALF_UP), daysLeft, depletionDate,
                status, atRisk, atRisk ? suggestedReorder(onHand, minLevel, dailyUsage, horizonDays) : null,
                historyDays, removals);
    }

    /**
     * Enough to cover expected usage over the warning period and still have the minimum level left, in whole
     * items; null when nothing needs ordering.
     */
    static BigDecimal suggestedReorder(BigDecimal onHand, BigDecimal minLevel, BigDecimal dailyUsage,
                                       int horizonDays) {
        BigDecimal usage = dailyUsage == null ? BigDecimal.ZERO : dailyUsage.multiply(BigDecimal.valueOf(horizonDays));
        BigDecimal needed = usage.add(minLevel).subtract(onHand.max(BigDecimal.ZERO))
                .setScale(0, RoundingMode.CEILING);
        return needed.signum() > 0 ? needed : null;
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
