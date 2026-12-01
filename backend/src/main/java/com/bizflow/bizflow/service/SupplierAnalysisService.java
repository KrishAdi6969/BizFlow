package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.SupplierComparisonResponse;
import com.bizflow.bizflow.dto.SupplierComparisonResponse.DailyPricePoint;
import com.bizflow.bizflow.dto.SupplierComparisonResponse.PricePoint;
import com.bizflow.bizflow.dto.SupplierComparisonResponse.Supplier;
import com.bizflow.bizflow.entity.StockTransaction;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static java.util.stream.Collectors.groupingBy;

@Service
@RequiredArgsConstructor
public class SupplierAnalysisService {
    private static final int MAX_RANGE_DAYS = 731;
    private final AuthRepository authRepository;
    private final InventoryRepository inventoryRepository;
    private final StockTransactionRepository transactions;

    @Transactional(readOnly = true)
    public SupplierComparisonResponse compare(String email, long itemId, LocalDate start, LocalDate end) {
        Long businessId = requireBusinessId(email);
        if (itemId <= 0 || start.isAfter(end) || ChronoUnit.DAYS.between(start, end) >= MAX_RANGE_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Provide a positive item ID and an ordered date range of at most " + MAX_RANGE_DAYS + " days.");
        }
        var item = inventoryRepository.findByIdAndBusinessId(itemId, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item was not found."));
        return new SupplierComparisonResponse(itemId, item.getName(), item.getUnit(), start, end,
                suppliers(transactions.findSupplierReceipts(businessId, itemId, start, end)));
    }

    @Transactional(readOnly = true)
    public List<SupplierComparisonResponse> compareAll(String email, LocalDate start, LocalDate end) {
        Long businessId = requireBusinessId(email);
        return transactions.findSupplierReceipts(businessId, null, start, end).stream()
                .filter(receipt -> !receipt.getSupplier().isBlank())
                .collect(groupingBy(receipt -> receipt.getItem().getId(), TreeMap::new,
                        java.util.stream.Collectors.toList()))
                .values().stream()
                .map(receipts -> {
                    var item = receipts.getFirst().getItem();
                    return new SupplierComparisonResponse(item.getId(), item.getName(), item.getUnit(), start, end,
                            suppliers(receipts));
                })
                .toList();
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

    private List<Supplier> suppliers(List<StockTransaction> receipts) {
        Map<String, List<StockTransaction>> receiptsBySupplier = receipts.stream()
                .filter(receipt -> !receipt.getSupplier().isBlank())
                .collect(groupingBy(receipt -> receipt.getSupplier().strip(), TreeMap::new,
                        java.util.stream.Collectors.toList()));

        return receiptsBySupplier.entrySet().stream()
                .map(entry -> summarize(entry.getKey(), entry.getValue()))
                .toList();

    }

    private Supplier summarize(String name, List<StockTransaction> receipts) {
        StockTransaction latest = receipts.getFirst();
        List<StockTransaction> priced = receipts.stream()
                .filter(receipt -> receipt.getUnitCost() != null)
                .toList();
        BigDecimal quantityReceived = receipts.stream()
                .map(StockTransaction::getQuantityChange)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<LocalDate, List<StockTransaction>> byMonth = priced.stream()
                .collect(groupingBy(receipt -> receipt.getTransactionDate().withDayOfMonth(1),
                        TreeMap::new, java.util.stream.Collectors.toList()));
        List<PricePoint> trend = byMonth.entrySet().stream()
                .map(entry -> new PricePoint(entry.getKey(), weightedUnitCost(entry.getValue())))
                .toList();
        Map<LocalDate, List<StockTransaction>> byDay = priced.stream()
                .collect(groupingBy(StockTransaction::getTransactionDate,
                        TreeMap::new, java.util.stream.Collectors.toList()));
        List<DailyPricePoint> dailyTrend = byDay.entrySet().stream()
                .map(entry -> new DailyPricePoint(entry.getKey(), weightedUnitCost(entry.getValue())))
                .toList();
        BigDecimal latestUnitCost = priced.isEmpty() ? null : priced.getFirst().getUnitCost();
        return new Supplier(name, latestUnitCost, latest.getTransactionDate(), quantityReceived, trend, dailyTrend);
    }

    private BigDecimal weightedUnitCost(List<StockTransaction> receipts) {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal quantity = BigDecimal.ZERO;
        for (StockTransaction receipt : receipts) {
            quantity = quantity.add(receipt.getQuantityChange());
            total = total.add(receipt.getQuantityChange().multiply(receipt.getUnitCost()));
        }
        return total.divide(quantity, 2, RoundingMode.HALF_UP);
    }
}
