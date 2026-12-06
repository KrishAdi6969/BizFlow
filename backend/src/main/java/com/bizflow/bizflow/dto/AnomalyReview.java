package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.AnomalyReviewOutcome;
import com.bizflow.bizflow.enums.AnomalyType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * An anomaly a manager has reviewed, kept as audit history. The purchase details and reasons are a snapshot taken
 * when it was reviewed, so the record stays as it was even if the item or stock history later changes.
 *
 * @param reviewedBy staff name of the reviewing manager, or their login email when they have none
 */
public record AnomalyReview(
        Long id,
        Long transactionId,
        String itemName,
        String unit,
        String supplier,
        String purchaser,
        LocalDate purchaseDate,
        BigDecimal quantity,
        BigDecimal unitCost,
        BigDecimal amount,
        List<AnomalyType> types,
        List<String> reasons,
        AnomalyReviewOutcome outcome,
        String note,
        String reviewedBy,
        Instant reviewedAt
) {
    public static AnomalyReview capture(ProcurementAnomaly anomaly, AnomalyReviewOutcome outcome,
                                        String note, Instant reviewedAt) {
        return new AnomalyReview(null, anomaly.transactionId(), anomaly.itemName(), anomaly.unit(),
                anomaly.supplier(), anomaly.purchaser(), anomaly.date(), anomaly.quantity(), anomaly.unitCost(),
                anomaly.amount(), anomaly.types(), anomaly.reasons(), outcome, note, null, reviewedAt);
    }
}
