package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.dto.AnomalyReview;
import com.bizflow.bizflow.dto.ProcurementAnomaly;
import com.bizflow.bizflow.dto.ProcurementAnomalyReport;
import com.bizflow.bizflow.dto.PurchaseRecord;
import com.bizflow.bizflow.dto.ReviewAnomalyRequest;
import com.bizflow.bizflow.repository.AnomalyReviewRepository;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Finds purchases (stock receipts with a unit cost) that differ significantly from the business's purchasing
 * history, using {@link ProcurementAnomalyDetector}, and keeps the managers' reviews of them as audit history.
 */
@Service("procurementAnomalyServiceImpl")
@RequiredArgsConstructor
public class ProcurementAnomalyService {
    /** Same limit as procurement spending: about two years. */
    static final int MAX_RANGE_DAYS = 731;

    private static final Comparator<ProcurementAnomaly> NEWEST_FIRST =
            Comparator.comparing(ProcurementAnomaly::date)
                    .thenComparing(ProcurementAnomaly::transactionId)
                    .reversed();

    private final StockTransactionRepository transactionRepository;
    private final AnomalyReviewRepository reviewRepository;
    private final AuthRepository authRepository;

    @Transactional(readOnly = true)
    public ProcurementAnomalyReport anomalies(String email, LocalDate start, LocalDate end) {
        long businessId = requireBusinessId(email);
        if (start.isAfter(end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date must be on or before the end date.");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_RANGE_DAYS) {
            String message = "Date range cannot be longer than " + MAX_RANGE_DAYS + " days.";
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        LocalDate historyStart = start.minusDays(ProcurementAnomalyDetector.LOOKBACK_DAYS);
        List<PurchaseRecord> purchases = transactionRepository.findPurchaseRecords(businessId, null, historyStart, end);
        Set<Long> reviewed = reviewRepository.findReviewedTransactionIds(businessId, start, end);
        var detected = ProcurementAnomalyDetector.detect(purchases, start, end);
        var unreviewed = detected.stream().filter(anomaly -> !reviewed.contains(anomaly.transactionId()));
        List<ProcurementAnomaly> anomalies = unreviewed.sorted(NEWEST_FIRST).toList();
        return new ProcurementAnomalyReport(start, end, anomalies);
    }

    @Transactional
    public AnomalyReview review(String email, long transactionId, ReviewAnomalyRequest request) {
        long businessId = requireBusinessId(email);
        var membership = authRepository.findUserIdByEmailAndBusinessId(email, businessId);
        if (membership.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No membership was found for this business.");
        }
        long userId = membership.get();
        if (reviewRepository.existsByTransactionId(businessId, transactionId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This anomaly has already been reviewed.");
        }
        // Detect again rather than trusting the client, so only real anomalies of this business can be reviewed
        ProcurementAnomaly anomaly = findAnomaly(businessId, transactionId);

        String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();
        Instant reviewedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        AnomalyReview review = AnomalyReview.capture(anomaly, request.outcome(), note, reviewedAt);
        long id = reviewRepository.insert(businessId, userId, review);
        return reviewRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<AnomalyReview> reviews(String email) {
        return reviewRepository.findByBusinessId(requireBusinessId(email));
    }

    private ProcurementAnomaly findAnomaly(long businessId, long transactionId) {
        int lookbackDays = ProcurementAnomalyDetector.LOOKBACK_DAYS;
        var history = transactionRepository.findPurchaseHistory(businessId, transactionId, lookbackDays);
        var receiptHistory = history.orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase not found."));
        LocalDate date = receiptHistory.targetDate();
        var flagged = ProcurementAnomalyDetector.detect(receiptHistory.purchases(), date, date);
        var matchingAnomaly = flagged.stream().filter(a -> a.transactionId().equals(transactionId)).findFirst();
        if (matchingAnomaly.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This purchase is not flagged as an anomaly.");
        }
        return matchingAnomaly.get();
    }

    private long requireBusinessId(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }
        Long businessId = authRepository.findBusinessIdByUserEmail(email);
        if (businessId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No business membership was found.");
        }
        return businessId;
    }
}
