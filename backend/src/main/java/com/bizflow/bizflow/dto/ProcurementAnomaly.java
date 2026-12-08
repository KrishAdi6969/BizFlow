package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.AnomalyType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A purchase that differs significantly from the business's purchasing history and has not been reviewed yet.
 *
 * @param transactionId id of the stock receipt; used to mark the anomaly as reviewed
 * @param supplier      null when it was not recorded
 * @param amount        what the purchase cost ({@code quantity × unitCost})
 * @param types         every reason the purchase was flagged, at least one
 * @param reasons       a sentence explaining each entry of {@code types}, in the same order
 */
public record ProcurementAnomaly(
        Long transactionId,
        Long itemId,
        String itemName,
        String unit,
        String supplier,
        String purchaser,
        LocalDate date,
        BigDecimal quantity,
        BigDecimal unitCost,
        BigDecimal amount,
        List<AnomalyType> types,
        List<String> reasons
) {
    public static ProcurementAnomaly flagged(PurchaseRecord purchase, List<AnomalyType> types, List<String> reasons) {
        String suppliedBy = purchase.supplier();
        String supplier = suppliedBy == null || suppliedBy.isBlank() ? null : suppliedBy.trim();
        return new ProcurementAnomaly(purchase.transactionId(), purchase.itemId(), purchase.itemName(), purchase.unit(),
                supplier, purchase.purchaser(), purchase.date(), purchase.quantity(), purchase.unitCost(),
                purchase.amount(), List.copyOf(types), List.copyOf(reasons));
    }
}
