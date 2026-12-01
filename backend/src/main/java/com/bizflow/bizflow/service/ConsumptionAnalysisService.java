package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.ConsumptionReport;
import com.bizflow.bizflow.dto.ItemOptionPage;
import com.bizflow.bizflow.enums.ConsumptionGrouping;

import java.time.LocalDate;

public interface ConsumptionAnalysisService {
    /** Consumption for the signed-in user's business between the dates, inclusive. itemId is optional. */
    ConsumptionReport consumption(String email, LocalDate from, LocalDate to, Long itemId, ConsumptionGrouping groupBy);

    ConsumptionReport consumptionForExport(String email, LocalDate from, LocalDate to, ConsumptionGrouping groupBy);

    /** Items whose name contains {@code q} (any case), alphabetical, one page at a time. Blank q lists all. */
    ItemOptionPage searchItems(String email, String q, int page, int size);
}
