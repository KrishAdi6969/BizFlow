package com.bizflow.bizflow.service;

import com.bizflow.bizflow.enums.ConsumptionGrouping;
import com.bizflow.bizflow.enums.SpendingGroupBy;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AnalysisExportService {
    public enum Report { FULL, PROCUREMENT_SPENDING, STOCK_CONSUMPTION, SUPPLIER_COMPARISON, FORECASTING, ANOMALIES }
    public enum Format { PDF, CSV }

    private final ProcurementAnalysisService procurement;
    private final ConsumptionAnalysisService consumption;
    private final SupplierAnalysisService suppliers;
    private final InventoryForecastService forecast;
    private final ProcurementAnomalyService anomalies;

    @Transactional(readOnly = true)
    public byte[] export(String email, Report report, YearMonth period, Format format) throws IOException {
        LocalDate today = LocalDate.now();
        LocalDate start = period.atDay(1);
        if (start.isAfter(today) || period.getYear() < 1900) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid month through the current month.");
        }
        LocalDate monthEnd = period.atEndOfMonth();
        LocalDate end = monthEnd.isAfter(today) ? today : monthEnd;

        List<AnalysisExportWriter.Section> sections = new ArrayList<>();
        if (report == Report.FULL || report == Report.PROCUREMENT_SPENDING) {
            sections.add(procurementSection(email, start, end));
        }
        if (report == Report.FULL || report == Report.STOCK_CONSUMPTION) {
            sections.add(consumptionSection(email, start, end));
        }
        if (report == Report.FULL || report == Report.SUPPLIER_COMPARISON) {
            sections.add(supplierSection(email, start, end));
        }
        if (report == Report.FULL || report == Report.FORECASTING) {
            sections.add(forecastSection(email));
        }
        if (report == Report.FULL || report == Report.ANOMALIES) {
            sections.add(anomalySection(email, start, end));
        }
        return switch (format) {
            case CSV -> AnalysisExportWriter.csv(start, end, sections);
            case PDF -> AnalysisExportWriter.pdf(start, end, sections);
        };
    }

    private AnalysisExportWriter.Section procurementSection(String email, LocalDate start, LocalDate end) {
        var data = procurement.spending(email, start, end, SpendingGroupBy.MONTH);
        var section = new AnalysisExportWriter.Section("Procurement spending");
        section.add("Summary", null, "", "", null, "Total spending", data.total(), "");
        section.add("Summary", null, "", "", null, "Previous spending", data.previousTotal(), "");
        section.add("Summary", null, "", "", null, "Purchase count", data.purchaseCount(), "receipts");
        data.suppliers().forEach(supplier ->
                section.add("Supplier", null, "", supplier.name(), null, "Spending", supplier.total(), ""));
        data.categories().forEach(category ->
                section.add("Category", null, "", category.name(), null, "Spending", category.total(), ""));
        return section;
    }

    private AnalysisExportWriter.Section consumptionSection(String email, LocalDate start, LocalDate end) {
        var data = consumption.consumptionForExport(email, start, end, ConsumptionGrouping.MONTH);
        var section = new AnalysisExportWriter.Section("Stock consumption");
        data.items().forEach(item -> {
            section.add("Item", item.itemId(), item.name(), "", null, "Consumed", item.total(), item.unit());
            section.add("Item", item.itemId(), item.name(), "", null, "Previous consumption", item.previousTotal(), item.unit());
            section.add("Item", item.itemId(), item.name(), "", null, "Change", item.changePercent(), "%");
        });
        return section;
    }

    private AnalysisExportWriter.Section forecastSection(String email) {
        var data = forecast.forecast(email, 14);
        var section = new AnalysisExportWriter.Section("Forecasting");
        section.add("Current snapshot", null, "", "", data.asOf(), "Outlook", data.horizonDays(), "days");
        section.add("Current snapshot", null, "", "", data.asOf(), "Items at risk", data.atRiskCount(), "items");
        data.items().forEach(item -> {
            section.add("Item", item.itemId(), item.name(), "", null, "Status",
                    label(item.status()), "");
            section.add("Item", item.itemId(), item.name(), "", null, "Current stock", item.onHand(), item.unit());
            section.add("Item", item.itemId(), item.name(), "", null, "Daily usage", item.dailyUsage(), item.unit());
            section.add("Item", item.itemId(), item.name(), "", item.depletionDate(),
                    "Estimated days left", item.daysLeft(), "days");
            if (item.suggestedReorder() != null) {
                section.add("Item", item.itemId(), item.name(), "", null,
                        "Suggested reorder", item.suggestedReorder(), item.unit());
            }
        });
        return section;
    }

    private AnalysisExportWriter.Section anomalySection(String email, LocalDate start, LocalDate end) {
        var section = new AnalysisExportWriter.Section("Anomalies");
        anomalies.anomalies(email, start, end).anomalies().forEach(anomaly ->
                addAnomaly(section, anomaly.transactionId(), anomaly.itemId(), anomaly.itemName(), anomaly.supplier(),
                        anomaly.date(), anomaly.quantity(), anomaly.unitCost(), anomaly.amount(), anomaly.unit(),
                        anomaly.reasons(), "Unreviewed"));
        anomalies.reviews(email).stream()
                .filter(review -> !review.purchaseDate().isBefore(start) && !review.purchaseDate().isAfter(end))
                .forEach(review -> addAnomaly(section, review.transactionId(), null, review.itemName(), review.supplier(),
                        review.purchaseDate(), review.quantity(), review.unitCost(), review.amount(), review.unit(),
                        review.reasons(), "Reviewed: " + label(review.outcome())));
        return section;
    }

    private void addAnomaly(AnalysisExportWriter.Section section, Long transactionId, Long itemId,
                            String itemName, String supplier, LocalDate date, BigDecimal quantity,
                            BigDecimal unitCost, BigDecimal amount, String unit, List<String> reasons, String status) {
        String group = "Receipt #" + transactionId;
        String source = supplier == null ? "Unknown supplier" : supplier;
        section.add(group, itemId, itemName, source, date, "Review status", status, "");
        section.add(group, itemId, itemName, source, date, "Quantity received", quantity, unit);
        section.add(group, itemId, itemName, source, date, "Unit price", unitCost, "per " + unit);
        section.add(group, itemId, itemName, source, date, "Purchase total", amount, "");
        for (String reason : reasons) {
            section.add(group, itemId, itemName, source, date, "Flag reason", reason, "");
        }
    }

    private static String label(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private AnalysisExportWriter.Section supplierSection(String email, LocalDate start, LocalDate end) {
        var section = new AnalysisExportWriter.Section("Supplier comparison");
        suppliers.compareAll(email, start, end).forEach(item -> item.suppliers().forEach(supplier -> {
            section.add("Supplier", item.itemId(), item.itemName(), supplier.name(), supplier.latestReceiptDate(),
                    "Quantity received", supplier.quantityReceived(), item.unit());
            if (supplier.latestUnitCost() != null) {
                section.add("Supplier", item.itemId(), item.itemName(), supplier.name(), null,
                        "Latest unit price", supplier.latestUnitCost(), "per " + item.unit());
            }
            supplier.dailyPriceTrend().forEach(point ->
                    section.add("Supplier", item.itemId(), item.itemName(), supplier.name(), point.date(),
                            "Daily weighted unit price", point.weightedUnitCost(), "per " + item.unit()));
        }));
        return section;
    }
}
