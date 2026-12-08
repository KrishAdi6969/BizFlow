package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.dto.ProcurementAnomaly;
import com.bizflow.bizflow.dto.PurchaseRecord;
import com.bizflow.bizflow.enums.AnomalyType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProcurementAnomalyDetectorTest {
    private static final LocalDate START = LocalDate.of(2026, 11, 1);
    private static final LocalDate END = LocalDate.of(2026, 11, 30);
    private long nextId = 1;

    private PurchaseRecord purchase(long itemId, LocalDate date, String quantity, String unitCost) {
        return purchase(itemId, date, quantity, unitCost, "Harbour Dry Goods");
    }

    private PurchaseRecord purchase(long itemId, LocalDate date, String quantity, String unitCost, String supplier) {
        return new PurchaseRecord(nextId++, itemId, "Flour", "kg", supplier, new BigDecimal(quantity),
                new BigDecimal(unitCost), date, "Sam Lee");
    }

    /** Three ordinary October purchases of item 1: 10 kg at $2.00 ($20). */
    private List<PurchaseRecord> usualHistory() {
        List<PurchaseRecord> history = new ArrayList<>();
        history.add(purchase(1, LocalDate.of(2026, 10, 1), "10", "2.00"));
        history.add(purchase(1, LocalDate.of(2026, 10, 10), "10", "2.00"));
        history.add(purchase(1, LocalDate.of(2026, 10, 20), "10", "2.00"));
        return history;
    }

    @Test
    void ordinaryPurchasesAreNotFlagged() {
        List<PurchaseRecord> purchases = usualHistory();
        purchases.add(purchase(1, LocalDate.of(2026, 11, 5), "15", "2.40"));

        assertThat(ProcurementAnomalyDetector.detect(purchases, START, END)).isEmpty();
    }

    @Test
    void flagsUnusuallyHighQuantityAndSpendWithReasonsAndDetails() {
        List<PurchaseRecord> purchases = usualHistory();
        PurchaseRecord big = purchase(1, LocalDate.of(2026, 11, 5), "30", "2.00");
        purchases.add(big);

        List<ProcurementAnomaly> anomalies = ProcurementAnomalyDetector.detect(purchases, START, END);

        assertThat(anomalies).hasSize(1);
        ProcurementAnomaly anomaly = anomalies.get(0);
        assertThat(anomaly.transactionId()).isEqualTo(big.transactionId());
        assertThat(anomaly.itemName()).isEqualTo("Flour");
        assertThat(anomaly.purchaser()).isEqualTo("Sam Lee");
        assertThat(anomaly.date()).isEqualTo(LocalDate.of(2026, 11, 5));
        assertThat(anomaly.amount()).isEqualByComparingTo("60.00");
        assertThat(anomaly.types()).containsExactly(AnomalyType.HIGH_QUANTITY, AnomalyType.HIGH_SPEND);
        assertThat(anomaly.reasons()).containsExactly(
                "Quantity 30 kg is 3× the usual 10 kg (median of the 3 purchases of this item in the previous year).",
                "Spend of $60.00 is 3× the usual $20.00 (median of the 3 purchases of this item in the previous year).");
    }

    @Test
    void flagsAUnitCostWellAboveTheUsualPrice() {
        List<PurchaseRecord> purchases = usualHistory();
        purchases.add(purchase(1, LocalDate.of(2026, 11, 5), "10", "2.80"));

        List<ProcurementAnomaly> anomalies = ProcurementAnomalyDetector.detect(purchases, START, END);

        assertThat(anomalies).singleElement().satisfies(a -> {
            assertThat(a.types()).containsExactly(AnomalyType.PRICE_INCREASE);
            assertThat(a.reasons().get(0)).startsWith("Unit cost of $2.80 is 40% above the usual $2.00");
        });
    }

    @Test
    void needsEnoughHistoryBeforeJudgingQuantitySpendOrPrice() {
        List<PurchaseRecord> purchases = new ArrayList<>(usualHistory().subList(0, 2));
        purchases.add(purchase(1, LocalDate.of(2026, 11, 5), "100", "9.00"));

        assertThat(ProcurementAnomalyDetector.detect(purchases, START, END)).isEmpty();
    }

    @Test
    void comparesOnlyWithTheSameItemsPurchasesFromTheLastYear() {
        List<PurchaseRecord> purchases = new ArrayList<>();
        // Large purchases more than a year ago and of another item must not count as history
        purchases.add(purchase(1, LocalDate.of(2025, 10, 1), "1", "2.00"));
        purchases.add(purchase(1, LocalDate.of(2025, 10, 2), "1", "2.00"));
        purchases.add(purchase(1, LocalDate.of(2025, 10, 3), "1", "2.00"));
        purchases.add(purchase(2, LocalDate.of(2026, 10, 1), "1", "2.00"));
        purchases.add(purchase(2, LocalDate.of(2026, 10, 2), "1", "2.00"));
        purchases.add(purchase(2, LocalDate.of(2026, 10, 3), "1", "2.00"));
        purchases.add(purchase(1, LocalDate.of(2026, 11, 5), "50", "2.00"));

        assertThat(ProcurementAnomalyDetector.detect(purchases, START, END)).isEmpty();
    }

    @Test
    void usesTheMedianSoOnePastOutlierDoesNotHideTheNext() {
        List<PurchaseRecord> purchases = usualHistory();
        purchases.add(purchase(1, LocalDate.of(2026, 10, 25), "500", "2.00"));
        purchases.add(purchase(1, LocalDate.of(2026, 11, 5), "40", "2.00"));

        assertThat(ProcurementAnomalyDetector.detect(purchases, START, END))
                .singleElement()
                .satisfies(a -> assertThat(a.types()).contains(AnomalyType.HIGH_QUANTITY));
    }

    @Test
    void onlyReportsPurchasesInsideTheRange() {
        List<PurchaseRecord> purchases = usualHistory();
        purchases.add(purchase(1, LocalDate.of(2026, 10, 30), "100", "2.00"));
        purchases.add(purchase(1, LocalDate.of(2026, 12, 1), "100", "2.00"));

        assertThat(ProcurementAnomalyDetector.detect(purchases, START, END)).isEmpty();
    }

    @Test
    void flagsTheSecondOfTwoIdenticalReceiptsOnTheSameDayAsAPossibleDuplicate() {
        PurchaseRecord first = purchase(1, LocalDate.of(2026, 11, 5), "10", "2.00", "Harbour Dry Goods");
        PurchaseRecord second = purchase(1, LocalDate.of(2026, 11, 5), "10", "2.00", " harbour dry goods ");
        PurchaseRecord otherSupplier = purchase(1, LocalDate.of(2026, 11, 5), "10", "2.00", "Maritime Mills");

        List<ProcurementAnomaly> anomalies =
                ProcurementAnomalyDetector.detect(List.of(otherSupplier, second, first), START, END);

        assertThat(anomalies).singleElement().satisfies(a -> {
            assertThat(a.transactionId()).isEqualTo(second.transactionId());
            assertThat(a.types()).containsExactly(AnomalyType.POSSIBLE_DUPLICATE);
        });
    }
}
