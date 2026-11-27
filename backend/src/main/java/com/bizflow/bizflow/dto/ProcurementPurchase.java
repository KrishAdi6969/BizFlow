package com.bizflow.bizflow.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One stock receipt as a purchase: when it was received, from whom, into which category, and what it cost
 * ({@code quantity × unit cost}). Supplier and category are null when they were not recorded.
 */
public record ProcurementPurchase(LocalDate date, String supplier, String category, BigDecimal amount) {
}
