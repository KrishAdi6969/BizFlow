package com.bizflow.bizflow.service.impl;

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
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Flags purchases that differ significantly from the same item's purchasing history.
 *
 * <p>Each purchase is compared with that item's purchases in the {@value #LOOKBACK_DAYS} days before it. The
 * "typical" value is the median of those earlier purchases, so one past outlier does not hide the next. A purchase
 * is flagged when, compared with the typical earlier purchase:
 * <ul>
 *     <li>its quantity is at least {@link #QUANTITY_FACTOR} times as large ({@link AnomalyType#HIGH_QUANTITY}),</li>
 *     <li>it cost at least {@link #SPEND_FACTOR} times as much ({@link AnomalyType#HIGH_SPEND}), or</li>
 *     <li>its unit cost is at least {@link #PRICE_FACTOR} times as high ({@link AnomalyType#PRICE_INCREASE}).</li>
 * </ul>
 * These need at least {@value #MIN_HISTORY} earlier purchases: with fewer there is no pattern to differ from.
 * A purchase is also flagged as a {@link AnomalyType#POSSIBLE_DUPLICATE} when an earlier receipt on the same day
 * has the same item, supplier, quantity and unit cost.
 */
final class ProcurementAnomalyDetector {
    static final int LOOKBACK_DAYS = 365;
    static final int MIN_HISTORY = 3;
    static final BigDecimal QUANTITY_FACTOR = new BigDecimal("2");
    static final BigDecimal SPEND_FACTOR = new BigDecimal("2");
    static final BigDecimal PRICE_FACTOR = new BigDecimal("1.25");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private ProcurementAnomalyDetector() {
    }

    /**
     * @param purchases every purchase from {@value #LOOKBACK_DAYS} days before {@code start} up to {@code end}, in any
     *                  order; the earlier ones are only used as history
     * @return anomalies among the purchases dated {@code start} to {@code end}, inclusive, oldest first
     */
    static List<ProcurementAnomaly> detect(List<PurchaseRecord> purchases, LocalDate start, LocalDate end) {
        List<PurchaseRecord> ordered = purchases.stream()
                .sorted(Comparator.comparing(PurchaseRecord::date).thenComparing(PurchaseRecord::transactionId))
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
            if (exceeds(purchase.quantity(), typicalQuantity, QUANTITY_FACTOR)) {
                types.add(AnomalyType.HIGH_QUANTITY);
                reasons.add("Quantity " + quantity(purchase.quantity()) + unit + " is "
                        + times(purchase.quantity(), typicalQuantity) + " the usual "
                        + quantity(typicalQuantity) + unit + basis);
            }

            BigDecimal typicalAmount = median(history, PurchaseRecord::amount);
            if (exceeds(purchase.amount(), typicalAmount, SPEND_FACTOR)) {
                types.add(AnomalyType.HIGH_SPEND);
                reasons.add("Spend of " + money(purchase.amount()) + " is "
                        + times(purchase.amount(), typicalAmount) + " the usual " + money(typicalAmount) + basis);
            }

            BigDecimal typicalCost = median(history, PurchaseRecord::unitCost);
            if (exceeds(purchase.unitCost(), typicalCost, PRICE_FACTOR)) {
                types.add(AnomalyType.PRICE_INCREASE);
                reasons.add("Unit cost of " + money(purchase.unitCost()) + " is "
                        + percentAbove(purchase.unitCost(), typicalCost) + " above the usual "
                        + money(typicalCost) + basis);
            }
        }

        history.stream()
                .filter(p -> isDuplicate(p, purchase))
                .findFirst()
                .ifPresent(duplicate -> {
                    types.add(AnomalyType.POSSIBLE_DUPLICATE);
                    reasons.add("Same supplier, quantity and unit cost as another receipt of this item on the same "
                            + "day; it may have been entered twice.");
                });

        if (types.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new ProcurementAnomaly(purchase.transactionId(), purchase.itemId(),
                purchase.itemName(), purchase.unit(), blankToNull(purchase.supplier()), purchase.purchaser(),
                purchase.date(), purchase.quantity(), purchase.unitCost(), purchase.amount(),
                List.copyOf(types), List.copyOf(reasons)));
    }

    private static boolean isDuplicate(PurchaseRecord earlier, PurchaseRecord purchase) {
        return earlier.date().equals(purchase.date())
                && Objects.equals(normalize(earlier.supplier()), normalize(purchase.supplier()))
                && earlier.quantity().compareTo(purchase.quantity()) == 0
                && earlier.unitCost().compareTo(purchase.unitCost()) == 0;
    }

    /** True when {@code value} is at least {@code factor} times a positive {@code typical}. */
    private static boolean exceeds(BigDecimal value, BigDecimal typical, BigDecimal factor) {
        return typical.signum() > 0 && value.compareTo(typical.multiply(factor)) >= 0;
    }

    static BigDecimal median(List<PurchaseRecord> purchases, Function<PurchaseRecord, BigDecimal> value) {
        List<BigDecimal> sorted = purchases.stream().map(value).sorted().toList();
        int middle = sorted.size() / 2;
        if (sorted.size() % 2 == 1) {
            return sorted.get(middle);
        }
        return sorted.get(middle - 1).add(sorted.get(middle)).divide(BigDecimal.valueOf(2), 3, RoundingMode.HALF_UP);
    }

    private static String times(BigDecimal value, BigDecimal typical) {
        return value.divide(typical, 1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "×";
    }

    private static String percentAbove(BigDecimal value, BigDecimal typical) {
        return value.subtract(typical).multiply(HUNDRED).divide(typical, 0, RoundingMode.HALF_UP).toPlainString()
                + "%";
    }

    private static String quantity(BigDecimal value) {
        return value.setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static String money(BigDecimal value) {
        return "$" + value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
