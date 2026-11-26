package com.bizflow.bizflow.dto;

import java.math.BigDecimal;

/** The unit cost from an item's most recent stock receipt. */
public record ItemUnitCost(Long itemId, BigDecimal unitCost) {
}
