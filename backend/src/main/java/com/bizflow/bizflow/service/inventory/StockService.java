package com.bizflow.bizflow.service.inventory;

import com.bizflow.bizflow.dto.StockHistoryFilter;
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

import static com.bizflow.bizflow.enums.StockTransactionType.ADJUST;
import static com.bizflow.bizflow.enums.StockTransactionType.OPENING;
import static com.bizflow.bizflow.enums.StockTransactionType.RECEIVE;
import static com.bizflow.bizflow.enums.StockTransactionType.REMOVE;

@Service("stockServiceImpl")
@RequiredArgsConstructor
public class StockService {
    private static final int UNIT_COST_SCALE = 2;

    // Largest value inventory.quantity (DECIMAL(12,3)) can hold
    private static final BigDecimal MAX_QUANTITY = new BigDecimal("999999999.999");
    private static final int MAX_PAGE_SIZE = 100;
    private final InventoryRepository inventoryRepository;
    private final StockTransactionRepository transactionRepository;
    private final AuthRepository authRepository;
    private final InventoryAlertNotifier alertNotifier;

    @Transactional
    public StockTransactionResponse receive(String email, Long itemId, ReceiveStockRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = requireUserId(email);
        Inventory item = lockItem(itemId, businessId);

        BigDecimal before = item.getQuantity();
        BigDecimal received = request.quantity();
        BigDecimal after = before.add(received);
        if (after.compareTo(MAX_QUANTITY) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity on hand cannot exceed " + MAX_QUANTITY + ".");
        }
        item.setQuantity(after);

        LocalDate receivedOn = request.transactionDate();
        StockTransaction transaction = newTransaction(businessId, userId, item, new Movement(RECEIVE, received, before, receivedOn));
        transaction.setSupplier(normalize(request.supplier()));
        transaction.setUnitCost(request.unitCost().setScale(UNIT_COST_SCALE, RoundingMode.UNNECESSARY));
        return StockTransactionResponse.from(transactionRepository.saveAndFlush(transaction));
    }

    @Transactional
    public StockTransactionResponse remove(String email, Long itemId, RemoveStockRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = requireUserId(email);
        Inventory item = lockItem(itemId, businessId);

        BigDecimal before = item.getQuantity();
        if (request.quantity().compareTo(before) > 0) {
            String available = before.stripTrailingZeros().toPlainString();
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity removed exceeds available (" + available + ").");
        }
        item.setQuantity(before.subtract(request.quantity()));

        BigDecimal change = request.quantity().negate();
        LocalDate date = LocalDate.now();
        StockTransaction transaction = newTransaction(businessId, userId, item, new Movement(REMOVE, change, before, date));
        transaction.setReason(request.reason().name());
        transaction.setNote(normalize(request.note()));
        StockTransaction saved = transactionRepository.saveAndFlush(transaction);
        alertNotifier.notifyOnStockChange(item, before);
        return StockTransactionResponse.from(saved);
    }

    @Transactional
    public StockTransactionResponse adjust(String email, Long itemId, AdjustStockRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = requireUserId(email);
        Inventory item = lockItem(itemId, businessId);

        BigDecimal before = item.getQuantity();
        BigDecimal counted = request.countedQuantity();
        if (counted.compareTo(before) == 0) {
            String message = "Counted quantity matches the current quantity; there is nothing to adjust.";
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        String note = normalize(request.note());
        AdjustmentReason reason = request.reason();
        boolean needsNote = reason != null && reason.requiresNote();
        if (needsNote && note == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A note is required when the reason is Other.");
        }
        item.setQuantity(counted);

        BigDecimal change = counted.subtract(before);
        LocalDate date = LocalDate.now();
        StockTransaction transaction = newTransaction(businessId, userId, item, new Movement(ADJUST, change, before, date));
        transaction.setReason(reason.name());
        transaction.setNote(note);
        StockTransaction saved = transactionRepository.saveAndFlush(transaction);
        alertNotifier.notifyOnStockChange(item, before);
        return StockTransactionResponse.from(saved);
    }

    @Transactional
    public void recordNewItem(String email, Inventory item) {
        Long userId = requireUserId(email);
        Long businessId = item.getBusinessId();
        BigDecimal quantity = item.getQuantity();
        LocalDate date = LocalDate.now();
        StockTransaction opening = newTransaction(businessId, userId, item, new Movement(OPENING, quantity, BigDecimal.ZERO, date));
        transactionRepository.saveAndFlush(opening);
    }

    @Transactional(readOnly = true)
    public List<StockHistoryEntry> history(String email, StockHistoryFilter filter) {
        Long businessId = requireBusinessId(email);
        int page = filter.page();
        int size = filter.size();
        boolean invalidSize = size < 1 || size > MAX_PAGE_SIZE;
        if (page < 0 || invalidSize) {
            String message = "Page must be 0 or more and size between 1 and " + MAX_PAGE_SIZE + ".";
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        Long itemId = filter.itemId();
        if (itemId != null && inventoryRepository.findByIdAndBusinessId(itemId, businessId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found");
        }
        return transactionRepository.findHistory(businessId, itemId, filter.type(), PageRequest.of(page, size));
    }

    private Inventory lockItem(Long itemId, Long businessId) {
        var locked = inventoryRepository.findForUpdate(itemId, businessId);
        return locked.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));
    }

    private record Movement(StockTransactionType type, BigDecimal change, BigDecimal before, LocalDate date) {
    }

    private StockTransaction newTransaction(Long businessId, Long userId, Inventory item, Movement movement) {
        StockTransaction transaction = new StockTransaction();
        transaction.setType(movement.type());
        transaction.setBusinessId(businessId);
        transaction.setUserId(userId);
        transaction.setItem(item);
        transaction.setQuantityChange(movement.change());
        transaction.setQuantityBefore(movement.before());
        transaction.setQuantityAfter(item.getQuantity());
        transaction.setTransactionDate(movement.date());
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
        var active = authRepository.findUserByEmailAndEnabled(email, true);
        var user = active.orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found."));
        return user.getId();
    }

    private String normalize(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
