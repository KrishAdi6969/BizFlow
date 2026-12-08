package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.InventoryForecast;
import com.bizflow.bizflow.service.analytics.InventoryForecastService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

/**
 * Inventory forecasting for the signed-in user's business (managers only, see SecurityConfig).
 * Example: {@code GET /api/v1/analysis/forecast?horizonDays=14}
 */
@RestController
@RequestMapping("/api/v1/analysis/forecast")
@RequiredArgsConstructor
public class InventoryForecastController {
    private final InventoryForecastService forecastService;

    @GetMapping
    @Operation(summary = "Inventory depletion forecast",
            description = "Roles required: BUSINESS_MANAGER. Estimated depletion date of every item from its stock "
                    + "on hand and its consumption over the last 90 days. Items expected to run out within "
                    + "horizonDays (1–90, default 14) are at risk; items with under 7 days of history or fewer "
                    + "than 3 removals have insufficient data.")
    public InventoryForecast forecast(Principal principal, @RequestParam(defaultValue = InventoryForecast.DEFAULT_HORIZON_DAYS) int horizonDays) {
        return forecastService.forecast(principal == null ? null : principal.getName(), horizonDays);
    }
}
