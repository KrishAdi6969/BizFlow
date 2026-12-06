package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AuditReportSummary;
import com.bizflow.bizflow.dto.CreateManualAuditReportRequest;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.audit.AuditReportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuditReportControllerTest {
    private static final String EMAIL = "owner@example.com";
    private static final long BUSINESS_ID = 7L;
    private static final String REPORTS_URL = "/api/v1/audit/reports";
    private static final String MANUAL_URL = REPORTS_URL + "/manual";
    private static final String REPORT_ID = "5f0c9d2e-1111-4222-8333-944455556666";
    private AuditReportService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(AuditReportService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AuditReportController(service))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    @Test
    void savesManualReportWith201AndTrimmedFields() throws Exception {
        when(service.createManual(eq(EMAIL), eq(BUSINESS_ID), any())).thenReturn(response());
        mvc.perform(post(MANUAL_URL).principal(() -> EMAIL).header("BUSINESS_ID", BUSINESS_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":" Q3 audit ","auditDate":"2026-09-01","auditor":" KPMG ",
                                 "findings":"  ","amount":1500.50}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(REPORT_ID))
                .andExpect(jsonPath("$.source").value("manual"))
                .andExpect(jsonPath("$.auditDate").value("2026-09-01"));
        verify(service).createManual(EMAIL, BUSINESS_ID, new CreateManualAuditReportRequest("Q3 audit",
                LocalDate.of(2026, 9, 1), "KPMG", null, new BigDecimal("1500.50")));
    }

    @Test
    void acceptsReportWithOnlyRequiredFields() throws Exception {
        when(service.createManual(eq(EMAIL), eq(BUSINESS_ID), any())).thenReturn(response());
        mvc.perform(post(MANUAL_URL).principal(() -> EMAIL).header("BUSINESS_ID", BUSINESS_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Q3 audit\",\"auditDate\":\"2026-09-01\",\"auditor\":\"KPMG\"}"))
                .andExpect(status().isCreated());
        verify(service).createManual(EMAIL, BUSINESS_ID, new CreateManualAuditReportRequest("Q3 audit",
                LocalDate.of(2026, 9, 1), "KPMG", null, null));
    }

    @Test
    void reportsEachMissingRequiredFieldAndDoesNotSave() throws Exception {
        mvc.perform(post(MANUAL_URL).principal(() -> EMAIL).header("BUSINESS_ID", BUSINESS_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \",\"auditor\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.errors.title").value("Report title is required."))
                .andExpect(jsonPath("$.errors.auditDate").value("Audit date is required."))
                .andExpect(jsonPath("$.errors.auditor").value("Auditor is required."));
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}", "null", "{",
            "{\"title\":\"A\",\"auditDate\":\"01/09/2026\",\"auditor\":\"B\"}",
            "{\"title\":\"A\",\"auditDate\":\"2026-02-30\",\"auditor\":\"B\"}",
            "{\"title\":\"A\",\"auditDate\":\"2999-01-01\",\"auditor\":\"B\"}",
            "{\"title\":\"A\",\"auditDate\":\"2026-09-01\",\"auditor\":\"B\",\"amount\":-1}",
            "{\"title\":\"A\",\"auditDate\":\"2026-09-01\",\"auditor\":\"B\",\"amount\":1.001}",
            "{\"title\":\"A\",\"auditDate\":\"2026-09-01\",\"auditor\":\"B\",\"amount\":\"abc\"}"
    })
    void rejectsInvalidRequestWithoutSaving(String body) throws Exception {
        mvc.perform(post(MANUAL_URL).principal(() -> EMAIL).header("BUSINESS_ID", BUSINESS_ID).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void rejectsFieldsBeyondDatabaseLimits() throws Exception {
        for (String body : List.of(
                "{\"title\":\"" + "x".repeat(101) + "\",\"auditDate\":\"2026-09-01\",\"auditor\":\"B\"}",
                "{\"title\":\"A\",\"auditDate\":\"2026-09-01\",\"auditor\":\"" + "x".repeat(101) + "\"}",
                "{\"title\":\"A\",\"auditDate\":\"2026-09-01\",\"auditor\":\"B\",\"findings\":\""
                        + "x".repeat(2001) + "\"}")) {
            mvc.perform(post(MANUAL_URL).principal(() -> EMAIL).header("BUSINESS_ID", BUSINESS_ID).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void listsReportsOfCallersBusiness() throws Exception {
        when(service.list(EMAIL, BUSINESS_ID)).thenReturn(List.of(response()));
        mvc.perform(get(REPORTS_URL).principal(() -> EMAIL).header("BUSINESS_ID", BUSINESS_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Q3 audit"))
                .andExpect(jsonPath("$[0].auditor").value("KPMG"));
    }

    @Test
    void preservesForbiddenStatusInsteadOfReturning500() throws Exception {
        when(service.list(EMAIL, BUSINESS_ID)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "No business membership was found."));
        mvc.perform(get(REPORTS_URL).principal(() -> EMAIL).header("BUSINESS_ID", BUSINESS_ID))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void deletesReportWith204() throws Exception {
        mvc.perform(delete(REPORTS_URL + "/" + REPORT_ID).principal(() -> EMAIL).header("BUSINESS_ID", BUSINESS_ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).delete(EMAIL, BUSINESS_ID, REPORT_ID);
    }

    @Test
    void returns404WhenReportIsMissingOrBelongsToAnotherBusiness() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Audit report not found."))
                .when(service).delete(EMAIL, BUSINESS_ID, "missing");
        mvc.perform(delete(REPORTS_URL + "/missing").principal(() -> EMAIL).header("BUSINESS_ID", BUSINESS_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("Audit report not found."));
    }

    @Test
    void rejectsRequestWithoutBusinessIdHeader() throws Exception {
        mvc.perform(delete(REPORTS_URL + "/" + REPORT_ID).principal(() -> EMAIL))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    private AuditReportSummary response() {
        return new AuditReportSummary(REPORT_ID, "Q3 audit", "manual", null, Instant.parse("2026-10-20T12:00:00Z"),
                LocalDate.of(2026, 9, 1), "KPMG", null, new BigDecimal("1500.50"));
    }
}
