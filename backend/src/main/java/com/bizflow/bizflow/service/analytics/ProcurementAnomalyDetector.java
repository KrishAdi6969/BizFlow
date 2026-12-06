package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.dto.ProcurementAnomaly;
import com.bizflow.bizflow.dto.PurchaseRecord;
import com.bizflow.bizflow.enums.AnomalyType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Flags purchases that differ significantly from the same item's purchasing history.
 *
 * <p>Each purchase is compared with that item's purchases in the {@value #LOOKBACK_DAYS} days before it. The
 * "typical" value is the median of those earlier purchases, so one past outlier does not hide the next. A purchase
 * is flagged when, compared with the typical earlier purchase:
 * <ul>
 *     <li>its quantity is at least twice as large ({@link AnomalyType#HIGH_QUANTITY}),</li>
 *     <li>it cost at least twice as much ({@link AnomalyType#HIGH_SPEND}), or</li>
 *     <li>its unit cost is at least 1.25 times as high ({@link AnomalyType#PRICE_INCREASE}).</li>
 * </ul>
 * These need at least {@value #MIN_HISTORY} earlier purchases: with fewer there is no pattern to differ from.
 * A purchase is also flagged as a {@link AnomalyType#POSSIBLE_DUPLICATE} when an earlier receipt on the same day
 * has the same item, supplier, quantity and unit cost.
 */
final class ProcurementAnomalyDetector {
    static final int LOOKBACK_DAYS = 365;
    static final int MIN_HISTORY = 3;
    private static final Comparator<PurchaseRecord> ORDERED_BY_RECEIPT =
            Comparator.comparing(PurchaseRecord::date).thenComparing(PurchaseRecord::transactionId);
    private static final String DUPLICATE_REASON =
            "Same supplier, quantity and unit cost as another receipt of this item on the same "
                    + "day; it may have been entered twice.";
    private static final BigDecimal PERCENT_MULTIPLIER = BigDecimal.valueOf(100);
    private static final int MEDIAN_PAIR_SIZE = 2;
    private static final int MEDIAN_SCALE = 3;
    private static final int DISPLAY_RATIO_SCALE = 1;
    private static final int QUANTITY_SCALE = 3;
    private static final int CURRENCY_SCALE = 2;

    private ProcurementAnomalyDetector() {
    }

    /**
     * @param purchases every purchase from {@value #LOOKBACK_DAYS} days before {@code start} up to {@code end}, in any
     *                  order; the earlier ones are only used as history
     * @return anomalies among the purchases dated {@code start} to {@code end}, inclusive, oldest first
     */
    static List<ProcurementAnomaly> detect(List<PurchaseRecord> purchases, LocalDate start, LocalDate end) {
        List<PurchaseRecord> ordered = purchases.stream()
                .sorted(ORDERED_BY_RECEIPT)
                .toList();
        Map<Long, List<PurchaseRecord>> earlierByItem = new HashMap<>();
        List<ProcurementAnomaly> anomalies = new ArrayList<>();
        for (PurchaseRecord purchase : ordered) {
            List<PurchaseRecord> earlier = earlierByItem.computeIfAbsent(purchase.itemId(), id -> new ArrayList<>());
            if (!purchase.date().isBefore(start) && !purchase.date().isAfter(end)) {
                LocalDate since = purchase.date().minusDays(LOOKBACK_DAYS);
                List<PurchaseRecord> history = earlier.stream().filter(p -> !p.date().isBefore(since)).toList();
                check(purchase, history).ifPresent(anomalies::add);
            }
            earlier.add(purchase);
        }
        return anomalies;
    }

    private static Optional<ProcurementAnomaly> check(PurchaseRecord purchase, List<PurchaseRecord> history) {
        List<AnomalyType> types = new ArrayList<>();
        List<String> reasons = new ArrayList<>();
        String unit = purchase.unit() == null || purchase.unit().isBlank() ? "" : " " + purchase.unit().trim();

        if (history.size() >= MIN_HISTORY) {
            String basis = " (median of the " + history.size() + " purchases of this item in the previous year).";

            BigDecimal typicalQuantity = median(history, PurchaseRecord::quantity);
            if (AnomalyType.HIGH_QUANTITY.meetsThreshold(purchase.quantity(), typicalQuantity)) {
                types.add(AnomalyType.HIGH_QUANTITY);
                String actual = quantity(purchase.quantity()) + unit;
                String ratio = times(purchase.quantity(), typicalQuantity);
                String usual = quantity(typicalQuantity) + unit;
                reasons.add("Quantity " + actual + " is " + ratio + " the usual " + usual + basis);
            }

            BigDecimal typicalAmount = median(history, PurchaseRecord::amount);
            if (AnomalyType.HIGH_SPEND.meetsThreshold(purchase.amount(), typicalAmount)) {
                types.add(AnomalyType.HIGH_SPEND);
                String actual = money(purchase.amount());
                String ratio = times(purchase.amount(), typicalAmount);
                String usual = money(typicalAmount);
                reasons.add("Spend of " + actual + " is " + ratio + " the usual " + usual + basis);
            }

            BigDecimal typicalCost = median(history, PurchaseRecord::unitCost);
            if (AnomalyType.PRICE_INCREASE.meetsThreshold(purchase.unitCost(), typicalCost)) {
                types.add(AnomalyType.PRICE_INCREASE);
                String actual = money(purchase.unitCost());
                String increase = percentAbove(purchase.unitCost(), typicalCost);
                String usual = money(typicalCost);
                reasons.add("Unit cost of " + actual + " is " + increase + " above the usual " + usual + basis);
            }
        }

        if (history.stream().anyMatch(earlier -> earlier.matchesReceiptDetails(purchase))) {
            types.add(AnomalyType.POSSIBLE_DUPLICATE);
            reasons.add(DUPLICATE_REASON);
        }

        if (types.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(ProcurementAnomaly.flagged(purchase, types, reasons));
    }

    static BigDecimal median(List<PurchaseRecord> purchases, Function<PurchaseRecord, BigDecimal> value) {
        List<BigDecimal> sorted = purchases.stream().map(value).sorted().toList();
        int middle = sorted.size() / MEDIAN_PAIR_SIZE;
        if (sorted.size() % MEDIAN_PAIR_SIZE != 0) {
            return sorted.get(middle);
        }
        BigDecimal middleSum = sorted.get(middle - 1).add(sorted.get(middle));
        return middleSum.divide(BigDecimal.TWO, MEDIAN_SCALE, RoundingMode.HALF_UP);
    }

    private static String times(BigDecimal value, BigDecimal typical) {
        return value.divide(typical, DISPLAY_RATIO_SCALE, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "×";
    }

    private static String percentAbove(BigDecimal value, BigDecimal typical) {
        BigDecimal difference = value.subtract(typical).multiply(PERCENT_MULTIPLIER);
        BigDecimal percentage = difference.divide(typical, 0, RoundingMode.HALF_UP);
        return percentage.toPlainString() + "%";
    }

    private static String quantity(BigDecimal value) {
        return value.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static String money(BigDecimal value) {
        return "$" + value.setScale(CURRENCY_SCALE, RoundingMode.HALF_UP).toPlainString();
    }

}
