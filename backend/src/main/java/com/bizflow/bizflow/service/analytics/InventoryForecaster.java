package com.bizflow.bizflow.service.analytics;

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
    private static final int USAGE_CALCULATION_SCALE = 3;
    private static final int DISPLAY_USAGE_SCALE = 2;
    private static final int DAYS_LEFT_SCALE = 1;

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
        var forecasts = items.stream().map(item -> forecast(item, stats.get(item.getId()), today, horizonDays));
        return forecasts.sorted(MOST_URGENT_FIRST).toList();
    }

    static ItemForecast forecast(Inventory item, ItemUsageStats usage, LocalDate today, int horizonDays) {
        BigDecimal onHand = orZero(item.getQuantity());
        BigDecimal minLevel = orZero(item.getMinLevel());

        LocalDate firstMovement = usage == null ? null : usage.firstMovement();
        int historyDays = historyDays(firstMovement, today);
        long removals = usage == null || usage.removals() == null ? 0 : usage.removals();
        BigDecimal consumed = usage == null || usage.consumed() == null ? BigDecimal.ZERO : usage.consumed();

        BigDecimal dailyUsage = dailyUsage(consumed, historyDays, removals);

        ForecastStatus status;
        BigDecimal daysLeft = null;
        LocalDate depletionDate = null;
        if (onHand.signum() <= 0) {
            status = ForecastStatus.OUT_OF_STOCK;
            daysLeft = BigDecimal.ZERO.setScale(DAYS_LEFT_SCALE);
            depletionDate = today;
        } else if (dailyUsage == null) {
            status = ForecastStatus.INSUFFICIENT_DATA;
        } else if (dailyUsage.signum() == 0) {
            status = ForecastStatus.NOT_USED;
        } else {
            daysLeft = onHand.divide(dailyUsage, DAYS_LEFT_SCALE, RoundingMode.DOWN);
            depletionDate = today.plusDays(daysLeft.longValue());
            status = daysLeft.compareTo(BigDecimal.valueOf(horizonDays)) <= 0
                    ? ForecastStatus.RUNS_OUT_SOON : ForecastStatus.OK;
        }

        boolean atRisk = status.needsReorderWarning();
        BigDecimal displayedUsage = dailyUsage == null ? null
                : dailyUsage.setScale(DISPLAY_USAGE_SCALE, RoundingMode.HALF_UP);
        BigDecimal reorder = atRisk ? suggestedReorder(onHand, minLevel, dailyUsage, horizonDays) : null;
        var result = ItemForecast.builder();
        result.itemId(item.getId()).name(item.getName()).sku(item.getSku()).unit(item.getUnit());
        result.onHand(onHand).minLevel(minLevel).dailyUsage(displayedUsage);
        result.daysLeft(daysLeft).depletionDate(depletionDate).status(status);
        result.atRisk(atRisk).suggestedReorder(reorder);
        return result.historyDays(historyDays).removals(removals).build();
    }

    private static int historyDays(LocalDate firstMovement, LocalDate today) {
        if (firstMovement == null) {
            return 0;
        }
        LocalDate lookback = lookbackStart(today);
        LocalDate start = firstMovement.isAfter(lookback) ? firstMovement : lookback;
        return (int) ChronoUnit.DAYS.between(start, today) + 1;
    }

    private static BigDecimal dailyUsage(BigDecimal consumed, int historyDays, long removals) {
        boolean tooFewRemovals = removals != 0 && removals < MIN_REMOVALS;
        if (historyDays < MIN_HISTORY_DAYS || tooFewRemovals) {
            return null;
        }
        return consumed.divide(BigDecimal.valueOf(historyDays), USAGE_CALCULATION_SCALE, RoundingMode.HALF_UP);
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
