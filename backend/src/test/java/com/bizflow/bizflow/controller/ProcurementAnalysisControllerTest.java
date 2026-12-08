package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.ProcurementSpendingResponse;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse.Breakdown;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse.Bucket;
import com.bizflow.bizflow.enums.SpendingGroupBy;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.analytics.ProcurementAnalysisService;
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

class ProcurementAnalysisControllerTest {
    private static final String EMAIL = "manager@example.com";
    private static final String URL = "/api/v1/analysis/procurement";
    private static final LocalDate START = LocalDate.of(2026, 11, 1);
    private static final LocalDate END = LocalDate.of(2026, 11, 30);

    private ProcurementAnalysisService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(ProcurementAnalysisService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ProcurementAnalysisController(service))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    private static ProcurementSpendingResponse sample(SpendingGroupBy groupBy) {
        return new ProcurementSpendingResponse(
                START, END, LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 31), groupBy,
                new BigDecimal("325.50"), new BigDecimal("50.00"), new BigDecimal("551.0"), 3,
                List.of(new Bucket(START, new BigDecimal("325.50"))),
                List.of(new Breakdown("Supplier B", new BigDecimal("200.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.6144"), null)),
                List.of(new Breakdown("Dairy", new BigDecimal("200.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.6144"), null)));
    }

    @Test
    void returnsTheSpendingReport() throws Exception {
        when(service.spending(EMAIL, START, END, SpendingGroupBy.WEEK)).thenReturn(sample(SpendingGroupBy.WEEK));

        mvc.perform(get(URL).principal(() -> EMAIL)
                        .param("start", "2026-11-01").param("end", "2026-11-30").param("groupBy", "WEEK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.start").value("2026-11-01"))
                .andExpect(jsonPath("$.end").value("2026-11-30"))
                .andExpect(jsonPath("$.previousStart").value("2026-10-02"))
                .andExpect(jsonPath("$.previousEnd").value("2026-10-31"))
                .andExpect(jsonPath("$.groupBy").value("WEEK"))
                .andExpect(jsonPath("$.total").value(325.50))
                .andExpect(jsonPath("$.previousTotal").value(50.00))
                .andExpect(jsonPath("$.changePercent").value(551.0))
                .andExpect(jsonPath("$.purchaseCount").value(3))
                .andExpect(jsonPath("$.series[0].periodStart").value("2026-11-01"))
                .andExpect(jsonPath("$.series[0].total").value(325.50))
                .andExpect(jsonPath("$.suppliers[0].name").value("Supplier B"))
                .andExpect(jsonPath("$.suppliers[0].share").value(0.6144))
                .andExpect(jsonPath("$.suppliers[0].changePercent").isEmpty())
                .andExpect(jsonPath("$.categories[0].name").value("Dairy"));
    }

    @Test
    void groupsByMonthWhenGroupByIsOmitted() throws Exception {
        when(service.spending(EMAIL, START, END, SpendingGroupBy.MONTH)).thenReturn(sample(SpendingGroupBy.MONTH));

        mvc.perform(get(URL).principal(() -> EMAIL).param("start", "2026-11-01").param("end", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupBy").value("MONTH"));
        verify(service).spending(EMAIL, START, END, SpendingGroupBy.MONTH);
    }

    @Test
    void rejectsAnUnknownGroupBy() throws Exception {
        mvc.perform(get(URL).principal(() -> EMAIL)
                        .param("start", "2026-11-01").param("end", "2026-11-30").param("groupBy", "YEAR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for 'groupBy'"));
        verifyNoInteractions(service);
    }

    @Test
    void rejectsADateThatIsNotIsoFormatted() throws Exception {
        mvc.perform(get(URL).principal(() -> EMAIL).param("start", "01/11/2026").param("end", "2026-11-30"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for 'start'"));
        verifyNoInteractions(service);
    }

    @Test
    void passesServiceErrorsThrough() throws Exception {
        when(service.spending(any(), any(), any(), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Start date must be on or before the end date."));

        mvc.perform(get(URL).principal(() -> EMAIL).param("start", "2026-11-30").param("end", "2026-11-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Start date must be on or before the end date."));
    }
}
