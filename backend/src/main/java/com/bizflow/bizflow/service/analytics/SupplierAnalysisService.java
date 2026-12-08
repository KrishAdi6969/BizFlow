package com.bizflow.bizflow.service.analytics;

import com.bizflow.bizflow.dto.SupplierComparisonResponse;
import com.bizflow.bizflow.dto.SupplierComparisonResponse.DailyPricePoint;
import com.bizflow.bizflow.dto.SupplierComparisonResponse.PricePoint;
import com.bizflow.bizflow.dto.SupplierComparisonResponse.Supplier;
import com.bizflow.bizflow.entity.Inventory;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import java.util.function.Function;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;

@Service
@RequiredArgsConstructor
public class SupplierAnalysisService {
    private static final int MAX_RANGE_DAYS = 731;
    private static final int UNIT_COST_SCALE = 2;
    private final AuthRepository authRepository;
    private final InventoryRepository inventoryRepository;
    private final StockTransactionRepository transactions;

    @Transactional(readOnly = true)
    public SupplierComparisonResponse compare(String email, long itemId, LocalDate start, LocalDate end) {
        Long businessId = requireBusinessId(email);
        if (itemId <= 0 || !isSupportedRange(start, end)) {
            String message = "Provide a positive item ID and an ordered date range of at most "
                    + MAX_RANGE_DAYS + " days.";
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        var matchingItem = inventoryRepository.findByIdAndBusinessId(itemId, businessId);
        if (matchingItem.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item was not found.");
        }
        Inventory item = matchingItem.get();
        List<StockTransaction> receipts = transactions.findSupplierReceipts(businessId, itemId, start, end);
        List<Supplier> supplierSummaries = suppliers(receipts);
        return new SupplierComparisonResponse(itemId, item.getName(), item.getUnit(), start, end, supplierSummaries);
    }

    @Transactional(readOnly = true)
    public List<SupplierComparisonResponse> compareAll(String email, LocalDate start, LocalDate end) {
        Long businessId = requireBusinessId(email);
        List<StockTransaction> receipts = transactions.findSupplierReceipts(businessId, null, start, end);
        var named = namedReceipts(receipts);
        var receiptsByItem = groupReceipts(named, receipt -> receipt.getItem().getId());
        return receiptsByItem.values().stream()
                .map(group -> comparison(group.getFirst().getItem(), start, end, group))
                .toList();
    }

    private SupplierComparisonResponse comparison(Inventory item, LocalDate start, LocalDate end,
                                                   List<StockTransaction> receipts) {
        List<Supplier> supplierSummaries = suppliers(receipts);
        return new SupplierComparisonResponse(item.getId(), item.getName(), item.getUnit(), start, end,
                supplierSummaries);
    }

    private boolean isSupportedRange(LocalDate start, LocalDate end) {
        return !start.isAfter(end) && ChronoUnit.DAYS.between(start, end) < MAX_RANGE_DAYS;
    }



    private List<Supplier> suppliers(List<StockTransaction> receipts) {
        var named = namedReceipts(receipts);
        var receiptsBySupplier = groupReceipts(named, receipt -> receipt.getSupplier().strip());
        return receiptsBySupplier.entrySet().stream()
                .map(entry -> summarize(entry.getKey(), entry.getValue()))
                .toList();
    }

    private List<StockTransaction> namedReceipts(List<StockTransaction> receipts) {
        return receipts.stream().filter(receipt -> !receipt.getSupplier().isBlank()).toList();
    }

    private <K> Map<K, List<StockTransaction>> groupReceipts(
            List<StockTransaction> receipts, Function<StockTransaction, K> key) {
        return receipts.stream().collect(groupingBy(key, TreeMap::new, toList()));
    }

    private Supplier summarize(String name, List<StockTransaction> receipts) {
        StockTransaction latest = receipts.getFirst();
        List<StockTransaction> priced = receipts.stream()
                .filter(receipt -> receipt.getUnitCost() != null)
                .toList();
        var quantities = receipts.stream().map(StockTransaction::getQuantityChange);
        BigDecimal quantityReceived = quantities.reduce(BigDecimal.ZERO, BigDecimal::add);

        var byMonth = groupReceipts(priced, receipt -> receipt.getTransactionDate().withDayOfMonth(1));
        List<PricePoint> trend = new ArrayList<>();
        byMonth.forEach((date, group) -> trend.add(new PricePoint(date, weightedUnitCost(group))));

        var byDay = groupReceipts(priced, StockTransaction::getTransactionDate);
        List<DailyPricePoint> dailyTrend = new ArrayList<>();
        byDay.forEach((date, group) -> dailyTrend.add(new DailyPricePoint(date, weightedUnitCost(group))));

        BigDecimal latestUnitCost = priced.isEmpty() ? null : priced.getFirst().getUnitCost();
        LocalDate latestReceiptDate = latest.getTransactionDate();
        return new Supplier(name, latestUnitCost, latestReceiptDate, quantityReceived,
                List.copyOf(trend), List.copyOf(dailyTrend));
    }

    private BigDecimal weightedUnitCost(List<StockTransaction> receipts) {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal quantity = BigDecimal.ZERO;
        for (StockTransaction receipt : receipts) {
            quantity = quantity.add(receipt.getQuantityChange());
            total = total.add(receipt.getQuantityChange().multiply(receipt.getUnitCost()));
        }
        return total.divide(quantity, UNIT_COST_SCALE, RoundingMode.HALF_UP);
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
