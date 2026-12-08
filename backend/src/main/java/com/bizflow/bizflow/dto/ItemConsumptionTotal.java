package com.bizflow.bizflow.dto;

import java.math.BigDecimal;

/** How much of one item left stock in a period, as a positive quantity in the item's unit. */
public record ItemConsumptionTotal(Long itemId, String name, String unit, BigDecimal total) {
}
