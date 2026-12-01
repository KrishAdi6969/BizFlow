package com.bizflow.bizflow.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SupplierComparisonResponse(long itemId, String itemName, String unit,
                                         LocalDate start, LocalDate end, List<Supplier> suppliers) {
    public record Supplier(String name, BigDecimal latestUnitCost, LocalDate latestReceiptDate,
                           BigDecimal quantityReceived, List<PricePoint> priceTrend,
                           List<DailyPricePoint> dailyPriceTrend) {
    }

    public record DailyPricePoint(LocalDate date, BigDecimal weightedUnitCost) {
    }

    public record PricePoint(LocalDate monthStart, BigDecimal weightedUnitCost) {
    }
}
