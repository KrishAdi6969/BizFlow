package com.bizflow.bizflow.dto;

import java.math.BigDecimal;

/**
 * One item's consumption for the selected period.
 *
 * @param total         quantity consumed in the period, in {@code unit}
 * @param perWeek       average consumed per 7 days over the period
 * @param previousTotal quantity consumed in the previous period of the same length
 * @param changePercent change against the previous period; null when nothing was consumed then
 * @param averageOnHand time-weighted average quantity on hand over the period, in {@code unit}
 * @param turnover      total / averageOnHand: how many times the average stock was used up in the period.
 *                      Unit-free, so items in kg and L can be ranked together. Null when there was no stock on hand.
 * @param top           one of the three highest-turnover items
 */
public record ItemConsumption(
        Long itemId,
        String name,
        String unit,
        BigDecimal total,
        BigDecimal perWeek,
        BigDecimal previousTotal,
        BigDecimal changePercent,
        BigDecimal averageOnHand,
        BigDecimal turnover,
        boolean top
) {
    public ItemConsumption markTop() {
        return new ItemConsumption(itemId, name, unit, total, perWeek, previousTotal, changePercent,
                averageOnHand, turnover, true);
    }
}
