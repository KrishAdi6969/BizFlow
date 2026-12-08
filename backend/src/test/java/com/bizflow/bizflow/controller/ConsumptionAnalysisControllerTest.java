package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.service.analytics.ConsumptionAnalysisService.Selection;
import com.bizflow.bizflow.dto.ConsumptionPoint;
import com.bizflow.bizflow.dto.ConsumptionReport;
import com.bizflow.bizflow.dto.ItemConsumption;
import com.bizflow.bizflow.dto.ItemOption;
import com.bizflow.bizflow.dto.ItemOptionPage;
import com.bizflow.bizflow.enums.ConsumptionGrouping;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.analytics.ConsumptionAnalysisService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ConsumptionAnalysisControllerTest {
    private static final String EMAIL = "manager@example.com";
    private static final String URL = "/api/v1/analysis/consumption";
    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 14);

    private ConsumptionAnalysisService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(ConsumptionAnalysisService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ConsumptionAnalysisController(service))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    @Test
    void returnsTheReportForTheSignedInUser() throws Exception {
        when(service.consumption(EMAIL, new Selection(FROM, TO, 42L, ConsumptionGrouping.DAY))).thenReturn(new ConsumptionReport(
                FROM, TO, LocalDate.of(2026, 10, 18), LocalDate.of(2026, 10, 31), ConsumptionGrouping.DAY,
                List.of(new ItemConsumption(42L, "Flour", "kg", new BigDecimal("28"), new BigDecimal("14.00"),
                        new BigDecimal("20"), new BigDecimal("40.0"), new BigDecimal("14.00"), new BigDecimal("2.00"), true)),
                1, List.of(new ConsumptionPoint(FROM, FROM, new BigDecimal("4")))));

        mvc.perform(get(URL).principal(() -> EMAIL)
                        .param("from", "2026-11-01").param("to", "2026-11-14")
                        .param("itemId", "42").param("groupBy", "DAY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-11-01"))
                .andExpect(jsonPath("$.to").value("2026-11-14"))
                .andExpect(jsonPath("$.previousFrom").value("2026-10-18"))
                .andExpect(jsonPath("$.previousTo").value("2026-10-31"))
                .andExpect(jsonPath("$.groupBy").value("DAY"))
                .andExpect(jsonPath("$.items[0].itemId").value(42))
                .andExpect(jsonPath("$.items[0].name").value("Flour"))
                .andExpect(jsonPath("$.items[0].unit").value("kg"))
                .andExpect(jsonPath("$.items[0].total").value(28))
                .andExpect(jsonPath("$.items[0].perWeek").value(14.00))
                .andExpect(jsonPath("$.items[0].previousTotal").value(20))
                .andExpect(jsonPath("$.items[0].changePercent").value(40.0))
                .andExpect(jsonPath("$.items[0].averageOnHand").value(14.00))
                .andExpect(jsonPath("$.items[0].turnover").value(2.00))
                .andExpect(jsonPath("$.itemCount").value(1))
                .andExpect(jsonPath("$.items[0].top").value(true))
                .andExpect(jsonPath("$.series[0].start").value("2026-11-01"))
                .andExpect(jsonPath("$.series[0].end").value("2026-11-01"))
                .andExpect(jsonPath("$.series[0].quantity").value(4));
    }

    @Test
    void itemAndGroupingAreOptional() throws Exception {
        when(service.consumption(EMAIL, new Selection(FROM, TO, null, null))).thenReturn(new ConsumptionReport(
                FROM, TO, LocalDate.of(2026, 10, 18), LocalDate.of(2026, 10, 31), ConsumptionGrouping.WEEK,
                List.of(), 0, List.of()));

        mvc.perform(get(URL).principal(() -> EMAIL).param("from", "2026-11-01").param("to", "2026-11-14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupBy").value("WEEK"));
        verify(service).consumption(EMAIL, new Selection(FROM, TO, null, null));
    }

    @Test
    void missingDatesReturn400() throws Exception {
        mvc.perform(get(URL).principal(() -> EMAIL).param("from", "2026-11-01"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void malformedDateReturns400() throws Exception {
        mvc.perform(get(URL).principal(() -> EMAIL).param("from", "01/11/2026").param("to", "2026-11-14"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for 'from'"));
        verifyNoInteractions(service);
    }

    @Test
    void unknownGroupingReturns400() throws Exception {
        mvc.perform(get(URL).principal(() -> EMAIL)
                        .param("from", "2026-11-01").param("to", "2026-11-14").param("groupBy", "YEAR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for 'groupBy'"));
        verifyNoInteractions(service);
    }

    @Test
    void serviceValidationErrorsPassThrough() throws Exception {
        when(service.consumption(any(), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "The end date cannot be in the future."));

        mvc.perform(get(URL).principal(() -> EMAIL).param("from", "2026-11-01").param("to", "2026-11-14"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The end date cannot be in the future."));
    }

    @Test
    void searchesItemsForThePicker() throws Exception {
        when(service.searchItems(EMAIL, "flo", 1, 20)).thenReturn(
                new ItemOptionPage(List.of(new ItemOption(42L, "Flour", "25", "kg")), true));

        mvc.perform(get(URL + "/items").principal(() -> EMAIL).param("q", "flo").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].itemId").value(42))
                .andExpect(jsonPath("$.items[0].name").value("Flour"))
                .andExpect(jsonPath("$.items[0].sku").value("25"))
                .andExpect(jsonPath("$.items[0].unit").value("kg"))
                .andExpect(jsonPath("$.hasMore").value(true));
    }

    @Test
    void itemSearchDefaultsToTheFirstPageOf20() throws Exception {
        when(service.searchItems(EMAIL, null, 0, 20)).thenReturn(new ItemOptionPage(List.of(), false));

        mvc.perform(get(URL + "/items").principal(() -> EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasMore").value(false));
    }
}
