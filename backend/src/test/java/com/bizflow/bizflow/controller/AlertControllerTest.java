package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AlertFilter;
import com.bizflow.bizflow.dto.AlertResponse;
import com.bizflow.bizflow.dto.UnreadAlertCountResponse;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.inventory.AlertService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP layer tests for AlertController using standalone MockMvc and a mocked AlertService. */
class AlertControllerTest {

    private static final String EMAIL = "manager@example.com";

    private AlertService alertService;
    private MockMvc mvc;

    /** Wires AlertController with the shared exception handler so HTTP error codes match production. */
    @BeforeEach
    void setUp() {
        alertService = mock(AlertService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AlertController(alertService))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    /** Checks that GET /api/v1/alerts uses default paging (0, 50) and serializes alert fields as JSON. */
    @Test
    void listsAlertsWithDefaultPagination() throws Exception {
        when(alertService.listAlerts(EMAIL, 0, 50, AlertFilter.none())).thenReturn(List.of(sampleAlert()));

        mvc.perform(get("/api/v1/alerts").principal(() -> EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].category").value("INVENTORY"))
                .andExpect(jsonPath("$[0].severity").value("WARNING"))
                .andExpect(jsonPath("$[0].title").value("Low stock: Flour"))
                .andExpect(jsonPath("$[0].message").value("Flour is below minimum level."))
                .andExpect(jsonPath("$[0].read").value(false));
    }

    /** Checks that explicit paging, date range, category, and product-type params are forwarded. */
    @Test
    void forwardsCustomPaginationAndFilterParameters() throws Exception {
        AlertFilter expected = new AlertFilter(
                null, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 22), AlertCategory.INVENTORY, 5L);
        when(alertService.listAlerts(EMAIL, 2, 15, expected)).thenReturn(List.of());

        mvc.perform(get("/api/v1/alerts")
                        .param("page", "2")
                        .param("size", "15")
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-22")
                        .param("category", "INVENTORY")
                        .param("inventoryCategoryId", "5")
                        .principal(() -> EMAIL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(alertService).listAlerts(EMAIL, 2, 15, expected);
    }

    /** Checks that GET /api/v1/alerts/unread-count returns the unread count payload. */
    @Test
    void returnsUnreadAlertCount() throws Exception {
        when(alertService.getUnreadCount(EMAIL)).thenReturn(new UnreadAlertCountResponse(3L));

        mvc.perform(get("/api/v1/alerts/unread-count").principal(() -> EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(3));
    }

    /** Checks that PATCH /api/v1/alerts/{id}/read returns 204 No Content after marking the alert read. */
    @Test
    void marksSingleAlertAsRead() throws Exception {
        mvc.perform(patch("/api/v1/alerts/10/read").principal(() -> EMAIL))
                .andExpect(status().isNoContent());

        verify(alertService).markAsRead(EMAIL, 10L);
    }

    /** Checks that PATCH /api/v1/alerts/read-all returns 204 No Content after dismissing all unread alerts. */
    @Test
    void marksAllAlertsAsRead() throws Exception {
        mvc.perform(patch("/api/v1/alerts/read-all").principal(() -> EMAIL))
                .andExpect(status().isNoContent());

        verify(alertService).markAllAsRead(EMAIL);
    }

    /** Checks that a missing or cross-business alert surfaces as 404 rather than 500. */
    @Test
    void returnsNotFoundWhenAlertDoesNotExist() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert not found."))
                .when(alertService).markAsRead(EMAIL, 999L);

        mvc.perform(patch("/api/v1/alerts/999/read").principal(() -> EMAIL))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    /** Checks that missing authentication propagates as 401 Unauthorized. */
    @Test
    void returnsUnauthorizedWhenPrincipalIsMissing() throws Exception {
        when(alertService.getUnreadCount(null))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required."));

        mvc.perform(get("/api/v1/alerts/unread-count"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    /** Builds a sample AlertResponse for JSON serialization assertions. */
    private AlertResponse sampleAlert() {
        return new AlertResponse(
                10L,
                AlertCategory.INVENTORY,
                AlertSeverity.WARNING,
                "Low stock: Flour",
                "Flour is below minimum level.",
                "INVENTORY_ITEM",
                42L,
                Instant.parse("2026-11-22T18:00:00Z"),
                false
        );
    }
}
