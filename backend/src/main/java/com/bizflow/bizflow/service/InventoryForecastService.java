package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.InventoryForecast;

public interface InventoryForecastService {
    /**
     * Estimated depletion date of every item of the signed-in user's business, from today's stock and recent
     * consumption. Items expected to run out within {@code horizonDays} are flagged as at risk.
     */
    InventoryForecast forecast(String email, int horizonDays);
}
