package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AlertFilter;
import com.bizflow.bizflow.dto.AlertResponse;
import com.bizflow.bizflow.dto.UnreadAlertCountResponse;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.service.inventory.AlertService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * REST endpoints for viewing and dismissing application alerts.
 * Business scoping is always derived from the signed-in user's token rather than request parameters.
 */
@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
@Tag(name = "Alerts", description = "Business-scoped application alerts with per-user read tracking.")
public class AlertController {

    private final AlertService alertService;

    /** Lists alerts for the signed-in user's business, newest first, with optional filters. */
    @GetMapping
    @Operation(summary = "List alerts", description = "Returns business alerts newest first with optional date range, alert category, and product-type filters.")
    public List<AlertResponse> list(
            Principal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) Instant since,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) AlertCategory category,
            @RequestParam(required = false) Long inventoryCategoryId) {
        AlertFilter filter = new AlertFilter(since, from, to, category, inventoryCategoryId);
        return alertService.listAlerts(emailOf(principal), page, size, filter);
    }

    /** Returns the unread alert count used to show or hide the homepage bell indicator. */
    @GetMapping("/unread-count")
    @Operation(summary = "Get unread alert count", description = "Returns how many alerts are unread for the signed-in user.")
    public UnreadAlertCountResponse unreadCount(Principal principal) {
        return alertService.getUnreadCount(emailOf(principal));
    }

    /**
     * Marks a single alert as read for the signed-in user.
     * Uses PATCH + 204 because this partially updates read state and returns no response body.
     */
    @PatchMapping("/{alertId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark an alert as read")
    public void markAsRead(Principal principal, @PathVariable Long alertId) {
        alertService.markAsRead(emailOf(principal), alertId);
    }

    /** Marks all unread alerts in the signed-in user's business as read for this user. */
    @PatchMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark all alerts as read")
    public void markAllAsRead(Principal principal) {
        alertService.markAllAsRead(emailOf(principal));
    }

    private String emailOf(Principal principal) {
        return principal == null ? null : principal.getName();
    }
}
