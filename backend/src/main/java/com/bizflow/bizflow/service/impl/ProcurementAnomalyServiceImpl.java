package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.AnomalyReview;
import com.bizflow.bizflow.dto.ProcurementAnomaly;
import com.bizflow.bizflow.dto.ProcurementAnomalyReport;
import com.bizflow.bizflow.dto.PurchaseRecord;
import com.bizflow.bizflow.dto.ReviewAnomalyRequest;
import com.bizflow.bizflow.repository.AnomalyReviewRepository;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import com.bizflow.bizflow.service.ProcurementAnomalyService;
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
@Service
@RequiredArgsConstructor
public class ProcurementAnomalyServiceImpl implements ProcurementAnomalyService {
    /** Same limit as procurement spending: about two years. */
    static final int MAX_RANGE_DAYS = 731;

    private final StockTransactionRepository transactionRepository;
    private final AnomalyReviewRepository reviewRepository;
    private final AuthRepository authRepository;

    @Override
    @Transactional(readOnly = true)
    public ProcurementAnomalyReport anomalies(String email, LocalDate start, LocalDate end) {
        long businessId = requireBusinessId(email);
        if (start.isAfter(end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date must be on or before the end date.");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_RANGE_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Date range cannot be longer than " + MAX_RANGE_DAYS + " days.");
        }
        List<PurchaseRecord> purchases = transactionRepository.findPurchaseRecords(businessId, null,
                start.minusDays(ProcurementAnomalyDetector.LOOKBACK_DAYS), end);
        Set<Long> reviewed = reviewRepository.findReviewedTransactionIds(businessId, start, end);
        List<ProcurementAnomaly> anomalies = ProcurementAnomalyDetector.detect(purchases, start, end).stream()
                .filter(a -> !reviewed.contains(a.transactionId()))
                .sorted(Comparator.comparing(ProcurementAnomaly::date)
                        .thenComparing(ProcurementAnomaly::transactionId).reversed())
                .toList();
        return new ProcurementAnomalyReport(start, end, anomalies);
    }

    @Override
    @Transactional
    public AnomalyReview review(String email, long transactionId, ReviewAnomalyRequest request) {
        long businessId = requireBusinessId(email);
        long userId = authRepository.findUserIdByEmailAndBusinessId(email, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "No membership was found for this business."));
        if (reviewRepository.existsByTransactionId(businessId, transactionId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This anomaly has already been reviewed.");
        }
        // Detect again rather than trusting the client, so only real anomalies of this business can be reviewed
        ProcurementAnomaly anomaly = findAnomaly(businessId, transactionId);

        String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();
        AnomalyReview review = new AnomalyReview(null, anomaly.transactionId(), anomaly.itemName(), anomaly.unit(),
                anomaly.supplier(), anomaly.purchaser(), anomaly.date(), anomaly.quantity(), anomaly.unitCost(),
                anomaly.amount(), anomaly.types(), anomaly.reasons(), request.outcome(), note, null,
                Instant.now().truncatedTo(ChronoUnit.MICROS));
        long id = reviewRepository.insert(businessId, userId, review);
        return reviewRepository.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnomalyReview> reviews(String email) {
        return reviewRepository.findByBusinessId(requireBusinessId(email));
    }

    private ProcurementAnomaly findAnomaly(long businessId, long transactionId) {
        PurchaseRecord purchase = transactionRepository.findPurchaseRecord(businessId, transactionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase not found."));
        LocalDate date = purchase.date();
        List<PurchaseRecord> history = transactionRepository.findPurchaseRecords(businessId, purchase.itemId(),
                date.minusDays(ProcurementAnomalyDetector.LOOKBACK_DAYS), date);
        return ProcurementAnomalyDetector.detect(history, date, date).stream()
                .filter(a -> a.transactionId().equals(transactionId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "This purchase is not flagged as an anomaly."));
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
