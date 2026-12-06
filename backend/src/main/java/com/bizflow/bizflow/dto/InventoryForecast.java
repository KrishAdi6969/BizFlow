package com.bizflow.bizflow.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Estimated depletion dates for every inventory item, worked out from current stock and recent consumption.
 *
 * @param asOf          today: the date the forecast starts from
 * @param horizonDays   warning period; items expected to run out within it are at risk
 * @param lookbackDays  most days of consumption history the usage rate is averaged over
 * @param atRiskCount   items out of stock or running out within the warning period
 * @param items         most urgent first: out of stock, then soonest to run out, then not used, then insufficient data
 */
public record InventoryForecast(LocalDate asOf, int horizonDays, int lookbackDays, int atRiskCount,
                                List<ItemForecast> items) {
    /** The default warning horizon shared by the forecast endpoint and report export. */
    public static final int DEFAULT_HORIZON = 14;
    public static final String DEFAULT_HORIZON_DAYS = "" + DEFAULT_HORIZON;
}
