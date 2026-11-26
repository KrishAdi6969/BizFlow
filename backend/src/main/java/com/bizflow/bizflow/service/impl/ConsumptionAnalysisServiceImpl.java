package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.ConsumptionReport;
import com.bizflow.bizflow.enums.ConsumptionGrouping;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import com.bizflow.bizflow.service.ConsumptionAnalysisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class ConsumptionAnalysisServiceImpl implements ConsumptionAnalysisService {
    private final StockTransactionRepository transactionRepository;
    private final InventoryRepository inventoryRepository;
    private final AuthRepository authRepository;
    private final Clock clock;

    @Autowired
    public ConsumptionAnalysisServiceImpl(StockTransactionRepository transactionRepository,
                                          InventoryRepository inventoryRepository,
                                          AuthRepository authRepository) {
        this(transactionRepository, inventoryRepository, authRepository, Clock.systemDefaultZone());
    }

    public ConsumptionAnalysisServiceImpl(StockTransactionRepository transactionRepository,
                                          InventoryRepository inventoryRepository,
                                          AuthRepository authRepository, Clock clock) {
        this.transactionRepository = transactionRepository;
        this.inventoryRepository = inventoryRepository;
        this.authRepository = authRepository;
        this.clock = clock;
    }

    @Override
    public ConsumptionReport consumption(String email, LocalDate from, LocalDate to, Long itemId,
                                         ConsumptionGrouping groupBy) {
        return new ConsumptionReport(from, to, null, null, groupBy, List.of(), List.of());
    }
}
