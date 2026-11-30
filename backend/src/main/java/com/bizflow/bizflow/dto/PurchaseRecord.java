package com.bizflow.bizflow.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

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

    private static String displayName(String firstName, String lastName, String email) {
        String name = (trim(firstName) + " " + trim(lastName)).trim();
        return name.isEmpty() ? email : name;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
