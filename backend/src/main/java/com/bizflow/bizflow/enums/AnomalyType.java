package com.bizflow.bizflow.enums;

import java.math.BigDecimal;

/** Why a purchase (stock receipt) was flagged as unusual. */
public enum AnomalyType {
    /** Far more units than this item is usually bought in. */
    HIGH_QUANTITY("2"),
    /** The receipt cost far more than this item's purchases usually do. */
    HIGH_SPEND("2"),
    /** The unit cost is well above what was usually paid for this item. */
    PRICE_INCREASE("1.25"),
    /** Same item, date, supplier, quantity and unit cost as an earlier receipt: likely entered twice. */
    POSSIBLE_DUPLICATE(null);

    private final BigDecimal factor;

    AnomalyType(String factor) {
        this.factor = factor == null ? null : new BigDecimal(factor);
    }

    /** Whether a numeric observation meets the threshold against a positive historical median. */
    public boolean meetsThreshold(BigDecimal observed, BigDecimal median) {
        if (factor == null || median.signum() <= 0) {
            return false;
        }
        BigDecimal threshold = median.multiply(factor);
        return observed.compareTo(threshold) >= 0;
    }
}
