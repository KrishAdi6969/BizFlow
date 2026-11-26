package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.ConsumptionReport;
import com.bizflow.bizflow.enums.ConsumptionGrouping;

import java.time.LocalDate;

public interface ConsumptionAnalysisService {
    /** Consumption for the signed-in user's business between the dates, inclusive. itemId is optional. */
    ConsumptionReport consumption(String email, LocalDate from, LocalDate to, Long itemId, ConsumptionGrouping groupBy);
}
