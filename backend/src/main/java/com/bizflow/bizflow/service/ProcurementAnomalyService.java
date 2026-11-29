package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AnomalyReview;
import com.bizflow.bizflow.dto.ProcurementAnomalyReport;
import com.bizflow.bizflow.dto.ReviewAnomalyRequest;

import java.time.LocalDate;
import java.util.List;

public interface ProcurementAnomalyService {
    /** Unreviewed anomalies among the signed-in user's business's purchases from {@code start} to {@code end}. */
    ProcurementAnomalyReport anomalies(String email, LocalDate start, LocalDate end);

    /** Marks the anomalous purchase as reviewed and records it in the audit history. */
    AnomalyReview review(String email, long transactionId, ReviewAnomalyRequest request);

    /** The business's reviewed anomalies, most recently reviewed first. */
    List<AnomalyReview> reviews(String email);
}
