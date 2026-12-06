package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AnomalyReview;
import com.bizflow.bizflow.dto.ProcurementAnomalyReport;
import com.bizflow.bizflow.dto.ReviewAnomalyRequest;
import com.bizflow.bizflow.response.ErrorResponse;
import com.bizflow.bizflow.service.analytics.ProcurementAnomalyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

/**
 * Procurement anomaly detection for the signed-in user's business (managers only, see SecurityConfig).
 * Example: {@code GET /api/v1/analysis/anomalies?start=2026-09-01&end=2026-11-30}
 */
@RestController
@RequestMapping("/api/v1/analysis/anomalies")
@RequiredArgsConstructor
public class ProcurementAnomalyController {
    private final ProcurementAnomalyService anomalyService;

    @GetMapping
    @Operation(summary = "List unreviewed procurement anomalies",
            description = "Roles required: BUSINESS_MANAGER. Purchases between start and end (inclusive) whose "
                    + "quantity, spend or unit cost is far above the item's usual purchases in the previous year, "
                    + "or that look like duplicate entries. Newest first.")
    public ProcurementAnomalyReport anomalies(Principal principal,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
                                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return anomalyService.anomalies(email(principal), start, end);
    }

    @PostMapping("/{transactionId}/review")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Mark an anomaly as reviewed", description = "Roles required: BUSINESS_MANAGER.")
    @ApiResponse(responseCode = "201", description = "Review saved to the audit history")
    @ApiResponse(responseCode = "404", description = "No such purchase in the caller's business, or it is not "
            + "an anomaly", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Already reviewed",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public AnomalyReview review(Principal principal, @PathVariable long transactionId,
                                @Valid @RequestBody ReviewAnomalyRequest request) {
        return anomalyService.review(email(principal), transactionId, request);
    }

    @GetMapping("/reviews")
    @Operation(summary = "Anomaly review history",
            description = "Roles required: BUSINESS_MANAGER. Reviewed anomalies, most recently reviewed first.")
    public List<AnomalyReview> reviews(Principal principal) {
        return anomalyService.reviews(email(principal));
    }

    private static String email(Principal principal) {
        return principal == null ? null : principal.getName();
    }
}
