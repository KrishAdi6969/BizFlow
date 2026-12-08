package com.bizflow.bizflow.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;

/**
 * One stock receipt with a unit cost, with the item and the person who recorded it resolved for display.
 *
 * @param transactionId id of the RECEIVE stock transaction
 * @param purchaser     staff name of whoever recorded the receipt, or their login email when they have none
 */
public record PurchaseRecord(
        Long transactionId,
        Long itemId,
        String itemName,
        String unit,
        String supplier,
        BigDecimal quantity,
        BigDecimal unitCost,
        LocalDate date,
        String purchaser
) {
    /** Used by the purchase queries: takes the raw staff name and email and works out {@code purchaser}. */
    public PurchaseRecord(Long transactionId, Long itemId, String itemName, String unit, String supplier,
                          BigDecimal quantity, BigDecimal unitCost, LocalDate date,
                          String firstName, String lastName, String email) {
        this(transactionId, itemId, itemName, unit, supplier, quantity, unitCost, date,
                displayName(firstName, lastName, email));
    }

    /** What the receipt cost: {@code quantity × unit cost}, to the cent. */
    public BigDecimal amount() {
        return quantity.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Compares receipt details after the caller has grouped both purchases by item.
     * Supplier names are compared without case or surrounding whitespace.
     */
    public boolean matchesReceiptDetails(PurchaseRecord other) {
        if (!date.equals(other.date)) {
            return false;
        }
        if (!supplierKey(supplier).equals(supplierKey(other.supplier))) {
            return false;
        }
        return quantity.compareTo(other.quantity) == 0 && unitCost.compareTo(other.unitCost) == 0;
    }

    private static String supplierKey(String supplier) {
        return trim(supplier).toLowerCase(Locale.ROOT);
    }

    private static String displayName(String firstName, String lastName, String email) {
        String name = (trim(firstName) + " " + trim(lastName)).trim();
        return name.isEmpty() ? email : name;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
