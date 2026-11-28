package com.bizflow.bizflow.repository;

import java.math.BigDecimal;

/** Native-query projection: an item's time-weighted average quantity on hand over a period. */
public interface ItemAverageStock {
    Long getItemId();

    BigDecimal getAverageOnHand();
}
