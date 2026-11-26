package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.ProcurementPurchase;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse.Breakdown;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse.Bucket;
import com.bizflow.bizflow.enums.SpendingGroupBy;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import com.bizflow.bizflow.service.ProcurementAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Procurement spending is what the business paid for stock it received: each RECEIVE transaction is worth
 * {@code quantity × unit cost}. Totals are compared with the period of the same length just before the range.
 */
@Service
@RequiredArgsConstructor
public class ProcurementAnalysisServiceImpl implements ProcurementAnalysisService {
    /** Keeps a daily chart to a sensible size (about two years of bars). */
    static final int MAX_RANGE_DAYS = 731;
    static final String UNKNOWN_SUPPLIER = "Unknown supplier";
    static final String UNCATEGORIZED = "Uncategorized";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final StockTransactionRepository transactionRepository;
    private final AuthRepository authRepository;

    @Override
    @Transactional(readOnly = true)
    public ProcurementSpendingResponse spending(String email, LocalDate start, LocalDate end, SpendingGroupBy groupBy) {
        Long businessId = requireBusinessId(email);
        if (start.isAfter(end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date must be on or before the end date.");
        }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > MAX_RANGE_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Date range cannot be longer than " + MAX_RANGE_DAYS + " days.");
        }
        LocalDate previousEnd = start.minusDays(1);
        LocalDate previousStart = previousEnd.minusDays(days - 1);

        // One query covers both periods; split them in memory
        List<ProcurementPurchase> all = transactionRepository.findPurchases(businessId, previousStart, end);
        List<ProcurementPurchase> current = all.stream().filter(p -> !p.date().isBefore(start)).toList();
        List<ProcurementPurchase> previous = all.stream().filter(p -> p.date().isBefore(start)).toList();

        BigDecimal total = sum(current);
        BigDecimal previousTotal = sum(previous);
        return new ProcurementSpendingResponse(
                start, end, previousStart, previousEnd, groupBy,
                total, previousTotal, percentChange(total, previousTotal), current.size(),
                series(current, start, end, groupBy),
                breakdown(current, previous, total, p -> orDefault(p.supplier(), UNKNOWN_SUPPLIER)),
                breakdown(current, previous, total, p -> orDefault(p.category(), UNCATEGORIZED)));
    }

    /** Every bucket from the one containing {@code start} to the one containing {@code end}, zero-filled. */
    private List<Bucket> series(List<ProcurementPurchase> purchases, LocalDate start, LocalDate end,
                                SpendingGroupBy groupBy) {
        Map<LocalDate, BigDecimal> totals = new LinkedHashMap<>();
        for (LocalDate cursor = bucketStart(start, groupBy); !cursor.isAfter(end); cursor = next(cursor, groupBy)) {
            totals.put(cursor, BigDecimal.ZERO);
        }
        for (ProcurementPurchase p : purchases) {
            totals.merge(bucketStart(p.date(), groupBy), p.amount(), BigDecimal::add);
        }
        List<Bucket> series = new ArrayList<>(totals.size());
        totals.forEach((periodStart, sum) -> series.add(new Bucket(periodStart, money(sum))));
        return series;
    }

    private List<Breakdown> breakdown(List<ProcurementPurchase> current, List<ProcurementPurchase> previous,
                                      BigDecimal total, Function<ProcurementPurchase, String> key) {
        Map<String, BigDecimal> now = totalsBy(current, key);
        Map<String, BigDecimal> before = totalsBy(previous, key);
        return now.entrySet().stream()
                .map(e -> {
                    BigDecimal prior = before.getOrDefault(e.getKey(), BigDecimal.ZERO);
                    BigDecimal share = total.signum() == 0
                            ? BigDecimal.ZERO
                            : e.getValue().divide(total, 4, RoundingMode.HALF_UP);
                    return new Breakdown(e.getKey(), money(e.getValue()), money(prior), share,
                            percentChange(e.getValue(), prior));
                })
                .sorted(Comparator.comparing(Breakdown::total).reversed().thenComparing(Breakdown::name))
                .toList();
    }

    private static Map<String, BigDecimal> totalsBy(List<ProcurementPurchase> purchases,
                                                    Function<ProcurementPurchase, String> key) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        purchases.forEach(p -> totals.merge(key.apply(p), p.amount(), BigDecimal::add));
        return totals;
    }

    static LocalDate bucketStart(LocalDate date, SpendingGroupBy groupBy) {
        return switch (groupBy) {
            case DAY -> date;
            case WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> date.withDayOfMonth(1);
        };
    }

    private static LocalDate next(LocalDate bucketStart, SpendingGroupBy groupBy) {
        return switch (groupBy) {
            case DAY -> bucketStart.plusDays(1);
            case WEEK -> bucketStart.plusWeeks(1);
            case MONTH -> bucketStart.plusMonths(1);
        };
    }

    /** Percent change rounded to one decimal, or null when there is nothing to compare against. */
    static BigDecimal percentChange(BigDecimal current, BigDecimal previous) {
        if (previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous).multiply(HUNDRED).divide(previous, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal sum(List<ProcurementPurchase> purchases) {
        return money(purchases.stream().map(ProcurementPurchase::amount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private Long requireBusinessId(String email) {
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
