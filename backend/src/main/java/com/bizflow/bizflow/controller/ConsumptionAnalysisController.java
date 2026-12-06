package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.service.analytics.ConsumptionAnalysisService.Selection;
import com.bizflow.bizflow.dto.ConsumptionReport;
import com.bizflow.bizflow.dto.ItemOptionPage;
import com.bizflow.bizflow.enums.ConsumptionGrouping;
import com.bizflow.bizflow.service.analytics.ConsumptionAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;

/** Stock consumption analysis for the signed-in user's business (Story #40). Managers only. */
@RestController
@RequestMapping("/api/v1/analysis")
@RequiredArgsConstructor
public class ConsumptionAnalysisController {
    private final ConsumptionAnalysisService consumptionAnalysisService;

    @GetMapping("/consumption")
    public ConsumptionReport consumption(Principal principal,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(required = false) Long itemId,
                                         @RequestParam(required = false) ConsumptionGrouping groupBy) {
        String email = principal == null ? null : principal.getName();
        var selection = new Selection(from, to, itemId, groupBy);
        return consumptionAnalysisService.consumption(email, selection);
    }

    /** Searchable item picker for the consumption screen: name contains q, alphabetical, paged. */
    @GetMapping("/consumption/items")
    public ItemOptionPage items(Principal principal,
                                @RequestParam(required = false) String q,
                                @RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "20") int size) {
        return consumptionAnalysisService.searchItems(principal == null ? null : principal.getName(), q, page, size);
    }
}
