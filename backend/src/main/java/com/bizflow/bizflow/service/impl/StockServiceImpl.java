package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.AdjustStockRequest;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.dto.StockHistoryEntry;
import com.bizflow.bizflow.dto.StockTransactionResponse;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.StockTransaction;
import com.bizflow.bizflow.enums.AdjustmentReason;
import com.bizflow.bizflow.enums.StockTransactionType;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.StockTransactionRepository;
import com.bizflow.bizflow.service.InventoryAlertNotifier;
import com.bizflow.bizflow.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StockServiceImpl implements StockService {
    // Largest value inventory.quantity (DECIMAL(12,3)) can hold
    private static final BigDecimal MAX_QUANTITY = new BigDecimal("999999999.999");
    private static final int MAX_PAGE_SIZE = 100;
    private final InventoryRepository inventoryRepository;
    private final StockTransactionRepository transactionRepository;
    private final AuthRepository authRepository;
    private final InventoryAlertNotifier alertNotifier;

    @Override
    @Transactional
    public StockTransactionResponse receive(String email, Long itemId, ReceiveStockRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = requireUserId(email);
        Inventory item = inventoryRepository.findForUpdate(itemId, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));

        BigDecimal before = item.getQuantity();
        BigDecimal after = before.add(request.quantity());
        if (after.compareTo(MAX_QUANTITY) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity on hand cannot exceed " + MAX_QUANTITY + ".");
        }
        item.setQuantity(after);

        StockTransaction transaction = newTransaction(StockTransactionType.RECEIVE, businessId, userId, item,
                request.quantity(), before, request.transactionDate());
        transaction.setSupplier(normalize(request.supplier()));
        transaction.setUnitCost(request.unitCost().setScale(2, RoundingMode.UNNECESSARY));
        return StockTransactionResponse.from(transactionRepository.saveAndFlush(transaction));
    }

    @Override
    @Transactional
    public StockTransactionResponse remove(String email, Long itemId, RemoveStockRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = requireUserId(email);
        Inventory item = inventoryRepository.findForUpdate(itemId, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));

        BigDecimal before = item.getQuantity();
        if (request.quantity().compareTo(before) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Quantity removed exceeds available (" + before.stripTrailingZeros().toPlainString() + ").");
        }
        item.setQuantity(before.subtract(request.quantity()));

        StockTransaction transaction = newTransaction(StockTransactionType.REMOVE, businessId, userId, item,
                request.quantity().negate(), before, LocalDate.now());
        transaction.setReason(request.reason().name());
        transaction.setNote(normalize(request.note()));
        StockTransaction saved = transactionRepository.saveAndFlush(transaction);
        alertNotifier.notifyOnStockChange(item, before);
        return StockTransactionResponse.from(saved);
    }

    @Override
    @Transactional
    public StockTransactionResponse adjust(String email, Long itemId, AdjustStockRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = requireUserId(email);
        Inventory item = inventoryRepository.findForUpdate(itemId, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));

        BigDecimal before = item.getQuantity();
        BigDecimal counted = request.countedQuantity();
        if (counted.compareTo(before) == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Counted quantity matches the current quantity; there is nothing to adjust.");
        }
        String note = normalize(request.note());
        if (request.reason() == AdjustmentReason.OTHER && note == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A note is required when the reason is Other.");
        }
        item.setQuantity(counted);

        StockTransaction transaction = newTransaction(StockTransactionType.ADJUST, businessId, userId, item,
                counted.subtract(before), before, LocalDate.now());
        transaction.setReason(request.reason().name());
        transaction.setNote(note);
        StockTransaction saved = transactionRepository.saveAndFlush(transaction);
        alertNotifier.notifyOnStockChange(item, before);
        return StockTransactionResponse.from(saved);
    }

    @Override
    @Transactional
    public void recordNewItem(String email, Inventory item) {
        Long userId = requireUserId(email);
        transactionRepository.saveAndFlush(newTransaction(StockTransactionType.OPENING, item.getBusinessId(), userId,
                item, item.getQuantity(), BigDecimal.ZERO, LocalDate.now()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockHistoryEntry> history(String email, Long itemId, StockTransactionType type, int page, int size) {
        Long businessId = requireBusinessId(email);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Page must be 0 or more and size between 1 and " + MAX_PAGE_SIZE + ".");
        }
        if (itemId != null && inventoryRepository.findByIdAndBusinessId(itemId, businessId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found");
        }
        return transactionRepository.findHistory(businessId, itemId, type, PageRequest.of(page, size));
    }

    private StockTransaction newTransaction(StockTransactionType type, Long businessId, Long userId, Inventory item,
                                            BigDecimal change, BigDecimal before, LocalDate date) {
        StockTransaction transaction = new StockTransaction();
        transaction.setType(type);
        transaction.setBusinessId(businessId);
        transaction.setUserId(userId);
        transaction.setItem(item);
        transaction.setQuantityChange(change);
        transaction.setQuantityBefore(before);
        transaction.setQuantityAfter(item.getQuantity());
        transaction.setTransactionDate(date);
        return transaction;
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

    private Long requireUserId(String email) {
        return authRepository.findUserByEmailAndEnabled(email, true)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found."))
                .getId();
    }

    private String normalize(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
