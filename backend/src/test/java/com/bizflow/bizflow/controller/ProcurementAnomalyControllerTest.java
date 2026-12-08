package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AnomalyReview;
import com.bizflow.bizflow.dto.ProcurementAnomaly;
import com.bizflow.bizflow.dto.ProcurementAnomalyReport;
import com.bizflow.bizflow.dto.ReviewAnomalyRequest;
import com.bizflow.bizflow.enums.AnomalyReviewOutcome;
import com.bizflow.bizflow.enums.AnomalyType;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.analytics.ProcurementAnomalyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProcurementAnomalyControllerTest {
    private static final String EMAIL = "manager@example.com";
    private static final String URL = "/api/v1/analysis/anomalies";
    private static final LocalDate START = LocalDate.of(2026, 9, 1);
    private static final LocalDate END = LocalDate.of(2026, 11, 30);

    private ProcurementAnomalyService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(ProcurementAnomalyService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ProcurementAnomalyController(service))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    private static AnomalyReview review() {
        return new AnomalyReview(5L, 42L, "Flour", "kg", "Harbour Dry Goods", "Sam Lee", LocalDate.of(2026, 11, 5),
                new BigDecimal("30.000"), new BigDecimal("2.00"), new BigDecimal("60.00"),
                List.of(AnomalyType.HIGH_QUANTITY), List.of("Quantity 30 kg is 3× the usual 10 kg."),
                AnomalyReviewOutcome.VALID, "Catering order", "Alex Manager", Instant.parse("2026-11-29T10:15:30Z"));
    }

    @Test
    void listsTheAnomaliesWithItemPurchaserDateAmountAndReason() throws Exception {
        when(service.anomalies(EMAIL, START, END)).thenReturn(new ProcurementAnomalyReport(START, END, List.of(
                new ProcurementAnomaly(42L, 1L, "Flour", "kg", "Harbour Dry Goods", "Sam Lee",
                        LocalDate.of(2026, 11, 5), new BigDecimal("30.000"), new BigDecimal("2.00"),
                        new BigDecimal("60.00"), List.of(AnomalyType.HIGH_QUANTITY),
                        List.of("Quantity 30 kg is 3× the usual 10 kg.")))));

        mvc.perform(get(URL).principal(() -> EMAIL).param("start", "2026-09-01").param("end", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anomalies[0].transactionId").value(42))
                .andExpect(jsonPath("$.anomalies[0].itemName").value("Flour"))
                .andExpect(jsonPath("$.anomalies[0].purchaser").value("Sam Lee"))
                .andExpect(jsonPath("$.anomalies[0].date").value("2026-11-05"))
                .andExpect(jsonPath("$.anomalies[0].amount").value(60.00))
                .andExpect(jsonPath("$.anomalies[0].types[0]").value("HIGH_QUANTITY"))
                .andExpect(jsonPath("$.anomalies[0].reasons[0]").value("Quantity 30 kg is 3× the usual 10 kg."));
    }

    @Test
    void requiresTheDateRange() throws Exception {
        mvc.perform(get(URL).principal(() -> EMAIL).param("start", "2026-09-01"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void marksAnAnomalyAsReviewed() throws Exception {
        when(service.review(eq(EMAIL), eq(42L), any())).thenReturn(review());

        mvc.perform(post(URL + "/42/review").principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"VALID\",\"note\":\"Catering order\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("VALID"))
                .andExpect(jsonPath("$.reviewedBy").value("Alex Manager"));
        verify(service).review(EMAIL, 42L, new ReviewAnomalyRequest(AnomalyReviewOutcome.VALID, "Catering order"));
    }

    @Test
    void rejectsAReviewWithoutAnOutcome() throws Exception {
        mvc.perform(post(URL + "/42/review").principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"x\"}"))
                .andExpect(status().isBadRequest());
        verify(service, never()).review(any(), anyLong(), any());
    }

    @Test
    void reportsAnAlreadyReviewedAnomalyAsAConflict() throws Exception {
        when(service.review(eq(EMAIL), eq(42L), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "This anomaly has already been reviewed."));

        mvc.perform(post(URL + "/42/review").principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"ERROR\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void returnsTheReviewHistory() throws Exception {
        when(service.reviews(EMAIL)).thenReturn(List.of(review()));

        mvc.perform(get(URL + "/reviews").principal(() -> EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].itemName").value("Flour"))
                .andExpect(jsonPath("$[0].note").value("Catering order"));
    }
}
