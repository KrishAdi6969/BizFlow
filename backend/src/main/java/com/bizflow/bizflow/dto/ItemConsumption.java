package com.bizflow.bizflow.dto;

import java.math.BigDecimal;

/**
 * One item's consumption for the selected period.
 *
 * @param total         quantity consumed in the period, in {@code unit}
 * @param perWeek       average consumed per 7 days over the period
 * @param previousTotal quantity consumed in the previous period of the same length
 * @param changePercent change against the previous period; null when nothing was consumed then
 * @param value         total at the latest receipt unit cost; null when the item has no recorded cost
 * @param top           one of the three highest-consumption items
 */
public record ItemConsumption(
        Long itemId,
        String name,
        String unit,
        BigDecimal total,
        BigDecimal perWeek,
        BigDecimal previousTotal,
        BigDecimal changePercent,
        BigDecimal value,
        boolean top
) {
}
