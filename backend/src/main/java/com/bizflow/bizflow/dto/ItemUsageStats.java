package com.bizflow.bizflow.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * An item's stock movements as used by the forecast.
 *
 * @param consumed      quantity removed (used, wasted or sold) in the look-back window, positive
 * @param removals      how many removals were recorded in the look-back window
 * @param firstMovement date of the item's earliest recorded stock movement: when its history starts
 */
public record ItemUsageStats(Long itemId, BigDecimal consumed, Long removals, LocalDate firstMovement) {
}
