package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.ProcurementSpendingResponse;
import com.bizflow.bizflow.enums.SpendingGroupBy;

import java.time.LocalDate;

public interface ProcurementAnalysisService {
    /** Procurement spending of the signed-in user's business between {@code start} and {@code end}, inclusive. */
    ProcurementSpendingResponse spending(String email, LocalDate start, LocalDate end, SpendingGroupBy groupBy);
}
