package com.bizflow.bizflow.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Unreviewed anomalies among purchases received between {@code start} and {@code end}, inclusive, newest first.
 * Each purchase is compared with the same item's purchases in the year before it.
 */
public record ProcurementAnomalyReport(LocalDate start, LocalDate end, List<ProcurementAnomaly> anomalies) {
}
