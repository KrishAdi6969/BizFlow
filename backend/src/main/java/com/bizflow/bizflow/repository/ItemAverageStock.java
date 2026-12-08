package com.bizflow.bizflow.repository;

import java.math.BigDecimal;

/** Native-query projection: an item's time-weighted average quantity on hand over a period. */
public record ItemAverageStock(Long itemId, BigDecimal averageOnHand) {
}
