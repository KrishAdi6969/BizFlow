package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.controller.AnalysisExportController;
import com.bizflow.bizflow.dto.AnomalyReview;
import com.bizflow.bizflow.dto.ConsumptionReport;
import com.bizflow.bizflow.dto.InventoryForecast;
import com.bizflow.bizflow.dto.ProcurementAnomaly;
import com.bizflow.bizflow.dto.ProcurementAnomalyReport;
import com.bizflow.bizflow.dto.ItemConsumption;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse;
import com.bizflow.bizflow.dto.SupplierComparisonResponse;
import com.bizflow.bizflow.enums.AnomalyReviewOutcome;
import com.bizflow.bizflow.enums.ConsumptionGrouping;
import com.bizflow.bizflow.enums.SpendingGroupBy;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AnalysisExportTest {
    private static final String EMAIL = "manager@example.test";
    private static final LocalDate START = LocalDate.of(2025, 10, 1);
    private static final LocalDate END = LocalDate.of(2025, 10, 31);
    private static final BigDecimal PRICE = new BigDecimal("2.75");
    private final ProcurementAnalysisService procurement = mock(ProcurementAnalysisService.class);
    private final ConsumptionAnalysisService consumption = mock(ConsumptionAnalysisService.class);
    private final SupplierAnalysisService suppliers = mock(SupplierAnalysisService.class);
    private final InventoryForecastService forecast = mock(InventoryForecastService.class);
    private final ProcurementAnomalyService anomalies = mock(ProcurementAnomalyService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new AnalysisExportController(new AnalysisExportService(procurement, consumption, suppliers, forecast, anomalies))).build();
    }

    @Test
    void fullPdfContainsAllFiveSections() throws Exception {
        when(procurement.spending(EMAIL, START, END, SpendingGroupBy.MONTH)).thenReturn(
                new ProcurementSpendingResponse(START, END, START.minusMonths(1), START.minusDays(1),
                        SpendingGroupBy.MONTH, PRICE, BigDecimal.ZERO, null, 1, List.of(), List.of(), List.of()));
        var item = new ItemConsumption(7L, "Flour", "kg", BigDecimal.ONE, BigDecimal.ONE,
                BigDecimal.ZERO, null, BigDecimal.ONE, BigDecimal.ONE, true);
        when(consumption.consumptionForExport(EMAIL, START, END, ConsumptionGrouping.MONTH)).thenReturn(
                new ConsumptionReport(START, END, START.minusMonths(1), START.minusDays(1),
                        ConsumptionGrouping.MONTH, List.of(item), 1, List.of()));
        when(suppliers.compareAll(EMAIL, START, END)).thenReturn(List.of(
                supplierReport("Caf\u00e9")));

        when(forecast.forecast(EMAIL, 14)).thenReturn(new InventoryForecast(END, 14, 90, 0, List.of()));
        when(anomalies.anomalies(EMAIL, START, END)).thenReturn(new ProcurementAnomalyReport(START, END, List.of()));

        byte[] file = mvc.perform(get("/api/v1/analysis/export")
                        .principal(() -> EMAIL).param("report", "FULL").param("period", "2025-10").param("format", "PDF"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"bizflow-full-2025-10.pdf\""))
                .andReturn().getResponse().getContentAsByteArray();

        try (var pdf = Loader.loadPDF(file)) {
            assertThat(new PDFTextStripper().getText(pdf))
                    .contains("Procurement spending", "Stock consumption", "Supplier comparison", "Forecasting", "Anomalies", "Flour", "Caf\u00e9");
        }
    }

    @Test
    void supplierCsvIncludesReceiptDateAndEscapesSpreadsheetFormulas() throws Exception {
        when(suppliers.compareAll(EMAIL, START, END)).thenReturn(List.of(
                supplierReport("=SUM(1,2)")));

        var response = mvc.perform(get("/api/v1/analysis/export")
                        .principal(() -> EMAIL).param("report", "SUPPLIER_COMPARISON")
                        .param("period", "2025-10").param("format", "CSV"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"bizflow-supplier-comparison-2025-10.csv\""))
                .andReturn().getResponse();

        assertThat(response.getContentAsString()).contains("Supplier comparison", "\"'=SUM(1,2)\"",
                "Daily weighted unit price", "2025-10-31", "2.75");
        verifyNoInteractions(procurement, consumption);
    }

    @Test
    void longPdfRepeatsTableHeadersAndKeepsTheLastRow() throws Exception {
        var section = new AnalysisExportWriter.Section("Supplier comparison");
        for (int index = 1; index <= 55; index++) {
            var source = new AnalysisExportWriter.RowSource("Supplier", 7L, "Flour", "Supplier " + index, END);
            section.add(source, "Daily weighted unit price", PRICE, "per kg");
        }

        try (var pdf = Loader.loadPDF(AnalysisExportWriter.pdf(START, END, List.of(section)))) {
            assertThat(pdf.getNumberOfPages()).isGreaterThan(1);
            var text = new PDFTextStripper();
            text.setStartPage(pdf.getNumberOfPages());
            assertThat(text.getText(pdf)).contains("Supplier comparison (continued)",
                    "Item / group", "Date", "Value / unit", "Supplier 55");
            var cover = new org.apache.pdfbox.rendering.PDFRenderer(pdf).renderImageWithDPI(0, 72);
            assertThat(cover.getRGB(50, 36) & 0xFFFFFF).isEqualTo(0x0F766E);
        }
    }

    @Test
    void forecastCsvLabelsTheCurrentSnapshotInsteadOfUsingTheRequestedMonthAsItsDate() throws Exception {
        LocalDate snapshot = LocalDate.of(2025, 11, 4);
        when(forecast.forecast(EMAIL, 14)).thenReturn(new InventoryForecast(snapshot, 14, 90, 0, List.of()));

        var response = mvc.perform(get("/api/v1/analysis/export").principal(() -> EMAIL)
                        .param("report", "FORECASTING").param("period", "2025-10").param("format", "CSV"))
                .andExpect(status().isOk()).andReturn().getResponse();

        assertThat(response.getContentAsString()).contains("Forecasting", "Current snapshot", "2025-11-04", "Outlook");
        verifyNoInteractions(procurement, consumption, suppliers, anomalies);
    }

    @Test
    void anomalyCsvIncludesOnlyReceiptsFromTheSelectedMonth() throws Exception {
        var open = new ProcurementAnomaly(10L, 7L, "Flour", "kg", "Supplier A", "Buyer",
                END, BigDecimal.ONE, PRICE, PRICE, List.of(), List.of("Unusual price"));
        when(anomalies.anomalies(EMAIL, START, END)).thenReturn(new ProcurementAnomalyReport(START, END, List.of(open)));
        var reviewed = new AnomalyReview(11L, 12L, "Sugar", "kg", "Supplier B", "Buyer", START,
                BigDecimal.ONE, PRICE, PRICE, List.of(), List.of("Large purchase"),
                AnomalyReviewOutcome.VALID, null, null, null);
        var outside = new AnomalyReview(13L, 14L, "Outside period", "kg", "Supplier C", "Buyer", START.minusDays(1),
                BigDecimal.ONE, PRICE, PRICE, List.of(), List.of(), AnomalyReviewOutcome.VALID, null, null, null);
        when(anomalies.reviews(EMAIL)).thenReturn(List.of(reviewed, outside));

        var response = mvc.perform(get("/api/v1/analysis/export").principal(() -> EMAIL)
                        .param("report", "ANOMALIES").param("period", "2025-10").param("format", "CSV"))
                .andExpect(status().isOk()).andReturn().getResponse();

        assertThat(response.getContentAsString()).contains("Anomalies", "Unreviewed", "Reviewed:",
                "Unusual price", "Large purchase", "Sugar").doesNotContain("Outside period");
    }

    private static SupplierComparisonResponse supplierReport(String name) {
        return new SupplierComparisonResponse(7L, "Flour", "kg", START, END,
                List.of(new SupplierComparisonResponse.Supplier(name, PRICE, END, BigDecimal.ONE, List.of(),
                        List.of(new SupplierComparisonResponse.DailyPricePoint(END, PRICE)))));
    }
}
