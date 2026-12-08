package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.SupplierComparisonResponse;
import com.bizflow.bizflow.service.analytics.SupplierAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/analysis/suppliers")
@RequiredArgsConstructor
public class SupplierAnalysisController {
    private final SupplierAnalysisService supplierAnalysisService;

    @GetMapping
    public SupplierComparisonResponse compare(
            Principal principal,
            @RequestParam long itemId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return supplierAnalysisService.compare(principal == null ? null : principal.getName(), itemId, start, end);
    }
}
