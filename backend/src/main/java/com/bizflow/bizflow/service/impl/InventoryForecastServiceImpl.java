package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.InventoryForecast;
import com.bizflow.bizflow.dto.ItemForecast;
import com.bizflow.bizflow.dto.ItemUsageStats;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import com.bizflow.bizflow.service.InventoryForecastService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Inventory forecasting. Nothing is stored: each request works from the current stock and stock history, so the
 * forecast reflects every receipt, removal and adjustment as soon as it is recorded.
 */
@Service
public class InventoryForecastServiceImpl implements InventoryForecastService {
    static final int MIN_HORIZON_DAYS = 1;
    static final int MAX_HORIZON_DAYS = 90;

    private final InventoryRepository inventoryRepository;
    private final StockTransactionRepository transactionRepository;
    private final AuthRepository authRepository;
    private final Clock clock;

    @Autowired
    public InventoryForecastServiceImpl(InventoryRepository inventoryRepository,
                                        StockTransactionRepository transactionRepository,
                                        AuthRepository authRepository) {
        this(inventoryRepository, transactionRepository, authRepository, Clock.systemDefaultZone());
    }

    public InventoryForecastServiceImpl(InventoryRepository inventoryRepository,
                                        StockTransactionRepository transactionRepository,
                                        AuthRepository authRepository, Clock clock) {
        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
        this.authRepository = authRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryForecast forecast(String email, int horizonDays) {
        Long businessId = requireBusinessId(email);
        if (horizonDays < MIN_HORIZON_DAYS || horizonDays > MAX_HORIZON_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The warning period must be between " + MIN_HORIZON_DAYS + " and " + MAX_HORIZON_DAYS + " days.");
        }
        LocalDate today = LocalDate.now(clock);
        Map<Long, ItemUsageStats> stats = transactionRepository
                .usageStats(businessId, InventoryForecaster.lookbackStart(today), today).stream()
                .collect(Collectors.toMap(ItemUsageStats::itemId, Function.identity()));
        List<ItemForecast> items = InventoryForecaster.forecast(
                inventoryRepository.findByBusinessIdOrderByNameAsc(businessId), stats, today, horizonDays);
        int atRisk = (int) items.stream().filter(ItemForecast::atRisk).count();
        return new InventoryForecast(today, horizonDays, InventoryForecaster.LOOKBACK_DAYS, atRisk, items);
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
