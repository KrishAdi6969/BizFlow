package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.service.analytics.AnalysisExportWriter.RowSource;
import com.bizflow.bizflow.dto.ProcurementAnomaly;
import com.bizflow.bizflow.dto.InventoryForecast;
import com.bizflow.bizflow.dto.SupplierComparisonResponse;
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
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AnalysisExportService {
    public enum Report {
        FULL, PROCUREMENT_SPENDING, STOCK_CONSUMPTION, SUPPLIER_COMPARISON, FORECASTING, ANOMALIES;

        private static final int EARLIEST_REPORT_YEAR = 1900;

        static boolean isSupportedYear(int year) {
            return year >= EARLIEST_REPORT_YEAR;
        }

        public String fileLabel() {
            return name().toLowerCase(Locale.ROOT).replace('_', '-');
        }
    }

    public enum Format {
        PDF("application/pdf"),
        CSV("text/csv; charset=UTF-8");

        private final String mediaType;

        Format(String mediaType) {
            this.mediaType = mediaType;
        }

        public String mediaType() {
            return mediaType;
        }

        public String extension() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final ProcurementAnalysisService procurement;
    private final ConsumptionAnalysisService consumption;
    private final SupplierAnalysisService suppliers;
    private final InventoryForecastService forecast;
    private final ProcurementAnomalyService anomalies;

    @Transactional(readOnly = true)
    public byte[] export(String email, Report report, YearMonth period, Format format) throws IOException {
        LocalDate today = LocalDate.now();
        LocalDate start = period.atDay(1);
        if (start.isAfter(today) || !Report.isSupportedYear(period.getYear())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid month through the current month.");
        }
        LocalDate monthEnd = period.atEndOfMonth();
        LocalDate end = monthEnd.isAfter(today) ? today : monthEnd;

        List<AnalysisExportWriter.Section> sections = report == null
                ? List.of() : sectionsFor(email, report, start, end);
        return switch (format) {
            case CSV -> AnalysisExportWriter.csv(start, end, sections);
            case PDF -> AnalysisExportWriter.pdf(start, end, sections);
        };
    }

    private List<AnalysisExportWriter.Section> sectionsFor(
            String email, Report report, LocalDate start, LocalDate end) {
        return switch (report) {
            case FULL -> fullReport(email, start, end);
            case PROCUREMENT_SPENDING -> List.of(procurementSection(email, start, end));
            case STOCK_CONSUMPTION -> List.of(consumptionSection(email, start, end));
            case SUPPLIER_COMPARISON -> {
                var comparisons = suppliers.compareAll(email, start, end);
                yield List.of(supplierSection(comparisons));
            }
            case FORECASTING -> List.of(forecastSection(email));
            case ANOMALIES -> List.of(anomalySection(email, start, end));
        };
    }

    private List<AnalysisExportWriter.Section> fullReport(String email, LocalDate start, LocalDate end) {
        var spending = procurementSection(email, start, end);
        var stock = consumptionSection(email, start, end);
        var supplierComparisons = suppliers.compareAll(email, start, end);
        var comparison = supplierSection(supplierComparisons);
        var outlook = forecastSection(email);
        var flaggedReceipts = anomalySection(email, start, end);
        return List.of(spending, stock, comparison, outlook, flaggedReceipts);
    }

    private AnalysisExportWriter.Section procurementSection(String email, LocalDate start, LocalDate end) {
        var data = procurement.spending(email, start, end, SpendingGroupBy.MONTH);
        var section = new AnalysisExportWriter.Section("Procurement spending");
        var summary = new RowSource("Summary", null, "", "", null);
        section.add(summary, "Total spending", data.total(), "");
        section.add(summary, "Previous spending", data.previousTotal(), "");
        section.add(summary, "Purchase count", data.purchaseCount(), "receipts");
        for (var supplier : data.suppliers()) {
            var source = new RowSource("Supplier", null, "", supplier.name(), null);
            section.add(source, "Spending", supplier.total(), "");
        }
        for (var category : data.categories()) {
            var source = new RowSource("Category", null, "", category.name(), null);
            section.add(source, "Spending", category.total(), "");
        }
        return section;
    }

    private AnalysisExportWriter.Section consumptionSection(String email, LocalDate start, LocalDate end) {
        var data = consumption.consumptionForExport(email, start, end, ConsumptionGrouping.MONTH);
        var section = new AnalysisExportWriter.Section("Stock consumption");
        for (var item : data.items()) {
            var source = new RowSource("Item", item.itemId(), item.name(), "", null);
            section.add(source, "Consumed", item.total(), item.unit());
            section.add(source, "Previous consumption", item.previousTotal(), item.unit());
            section.add(source, "Change", item.changePercent(), "%");
        }
        return section;
    }

    private AnalysisExportWriter.Section forecastSection(String email) {
        var data = forecast.forecast(email, InventoryForecast.DEFAULT_HORIZON);
        var section = new AnalysisExportWriter.Section("Forecasting");
        var snapshot = new RowSource("Current snapshot", null, "", "", data.asOf());
        section.add(snapshot, "Outlook", data.horizonDays(), "days");
        section.add(snapshot, "Items at risk", data.atRiskCount(), "items");
        for (var item : data.items()) {
            var source = new RowSource("Item", item.itemId(), item.name(), "", null);
            section.add(source, "Status", label(item.status()), "");
            section.add(source, "Current stock", item.onHand(), item.unit());
            section.add(source, "Daily usage", item.dailyUsage(), item.unit());
            section.add(source.on(item.depletionDate()), "Estimated days left", item.daysLeft(), "days");
            if (item.suggestedReorder() != null) {
                section.add(source, "Suggested reorder", item.suggestedReorder(), item.unit());
            }
        }
        return section;
    }

    private AnalysisExportWriter.Section anomalySection(String email, LocalDate start, LocalDate end) {
        var section = new AnalysisExportWriter.Section("Anomalies");
        var report = anomalies.anomalies(email, start, end);
        for (var anomaly : report.anomalies()) {
            var receipt = Receipt.forAnomaly(anomaly);
            var costs = new ReceiptAmounts(anomaly.quantity(), anomaly.unitCost(), anomaly.amount());
            addAnomaly(section, receipt, costs, new ReviewDetails("Unreviewed", anomaly.reasons()));
        }
        for (var review : anomalies.reviews(email)) {
            LocalDate date = review.purchaseDate();
            if (!date.isBefore(start) && !date.isAfter(end)) {
                var receipt = new Receipt(review.transactionId(), null, review.itemName(), review.supplier(),
                        date, review.unit());
                var costs = new ReceiptAmounts(review.quantity(), review.unitCost(), review.amount());
                var details = new ReviewDetails("Reviewed: " + label(review.outcome()), review.reasons());
                addAnomaly(section, receipt, costs, details);
            }
        }
        return section;
    }

    private record Receipt(Long transactionId, Long itemId, String itemName, String supplier,
                           LocalDate date, String unit) {
        static Receipt forAnomaly(ProcurementAnomaly anomaly) {
            Long transactionId = anomaly.transactionId();
            String itemName = anomaly.itemName();
            return new Receipt(transactionId, anomaly.itemId(), itemName, anomaly.supplier(),
                    anomaly.date(), anomaly.unit());
        }

        void addMetric(AnalysisExportWriter.Section section, String metric, Object value, String measure) {
            String group = "Receipt #" + transactionId;
            String source = supplier == null ? "Unknown supplier" : supplier;
            var row = new RowSource(group, itemId, itemName, source, date);
            section.add(row, metric, value, measure);
        }
    }

    private record ReceiptAmounts(BigDecimal quantity, BigDecimal unitCost, BigDecimal amount) {
    }

    private record ReviewDetails(String status, List<String> reasons) {
    }

    private void addAnomaly(AnalysisExportWriter.Section section, Receipt receipt, ReceiptAmounts costs,
                            ReviewDetails review) {
        receipt.addMetric(section, "Review status", review.status(), "");
        receipt.addMetric(section, "Quantity received", costs.quantity(), receipt.unit());
        receipt.addMetric(section, "Unit price", costs.unitCost(), "per " + receipt.unit());
        receipt.addMetric(section, "Purchase total", costs.amount(), "");
        for (String reason : review.reasons()) {
            receipt.addMetric(section, "Flag reason", reason, "");
        }
    }

    private static String label(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static AnalysisExportWriter.Section supplierSection(List<SupplierComparisonResponse> comparisons) {
        var section = new AnalysisExportWriter.Section("Supplier comparison");
        for (var item : comparisons) {
            for (var supplier : item.suppliers()) {
                addSupplier(section, item, supplier);
            }
        }
        return section;
    }

    private static void addSupplier(AnalysisExportWriter.Section section, SupplierComparisonResponse item,
                             SupplierComparisonResponse.Supplier supplier) {
        Long itemId = item.itemId();
        String itemName = item.itemName();
        String name = supplier.name();
        String unit = item.unit();
        String perUnit = "per " + unit;
        var source = new RowSource("Supplier", itemId, itemName, name, null);
        LocalDate receiptDate = supplier.latestReceiptDate();
        section.add(source.on(receiptDate), "Quantity received", supplier.quantityReceived(), unit);
        if (supplier.latestUnitCost() != null) {
            section.add(source, "Latest unit price", supplier.latestUnitCost(), perUnit);
        }
        for (var point : supplier.dailyPriceTrend()) {
            section.add(source.on(point.date()), "Daily weighted unit price", point.weightedUnitCost(), perUnit);
        }
    }
}
