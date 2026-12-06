package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.ProcurementSpendingResponse;
import com.bizflow.bizflow.enums.SpendingGroupBy;
import com.bizflow.bizflow.service.analytics.ProcurementAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;

/**
 * Procurement spending analysis for the signed-in user's business (managers only).
 * Example: {@code GET /api/v1/analysis/procurement?start=2026-06-01&end=2026-11-30&groupBy=MONTH}
 */
@RestController
@RequestMapping("/api/v1/analysis/procurement")
@RequiredArgsConstructor
public class ProcurementAnalysisController {
    private final ProcurementAnalysisService procurementAnalysisService;

    @GetMapping
    public ProcurementSpendingResponse spending(Principal principal,
                                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
                                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
                                                @RequestParam(defaultValue = "MONTH") SpendingGroupBy groupBy) {
        return procurementAnalysisService.spending(principal == null ? null : principal.getName(), start, end, groupBy);
    }
}
