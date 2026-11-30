package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.*;
import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import com.bizflow.bizflow.repository.InventoryItemRepository;
import com.bizflow.bizflow.repository.EquipmentRepository;
import com.bizflow.bizflow.service.ExpenseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExpenseServiceImpl implements ExpenseService {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");
    private final InventoryItemRepository inventoryRepository;
    private final ExpenseRepository expenseRepository;
    private final AuthRepository authRepository;
    private final EquipmentRepository equipmentRepository;

    @Override
    public List<EquipmentExpenseOption> equipmentOptions(String email) {
        return equipmentRepository.findByBusinessIdOrderByCreatedAtDescIdDesc(requireBusinessId(email))
                .stream().map(EquipmentExpenseOption::from).toList();
    }

    @Override
    @Transactional
    public ExpenseResponse createMaintenance(String email, CreateMaintenanceExpenseRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = authRepository.findUserByEmailAndEnabled(email, true)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found."))
                .getId();
        var equipment = equipmentRepository.findByIdAndBusinessId(request.equipmentId(), businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Equipment was not found."));
        // The repair date is not editable on the Expense page: it always comes from the Analysis page.
        if (equipment.getLastRepairDate() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Record the latest repair date for this equipment on the Analysis page first.");
        }
        Expense expense = new Expense();
        expense.setBusinessId(businessId);
        expense.setUserId(userId);
        expense.setCategory(ExpenseCategory.MAINTENANCE);
        expense.setEquipmentId(equipment.getId());
        expense.setName(equipment.getName());
        expense.setDescription(request.description());
        expense.setAmount(request.amount().setScale(2, RoundingMode.UNNECESSARY));
        expense.setExpenseDate(equipment.getLastRepairDate());
        return ExpenseResponse.from(expenseRepository.saveAndFlush(expense));
    }

    @Override
    public List<ExpenseResponse> list(String email, ExpenseCategory category, String month) {
        Long businessId = requireBusinessId(email);
        if (category == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expense category is required.");
        }
        YearMonth selected = ExpenseMonth.parse(month);
        List<Expense> expenses = selected == null
                ? expenseRepository.findByBusinessIdAndCategoryOrderByExpenseDateDescIdDesc(businessId, category)
                : expenseRepository.findByBusinessIdAndCategoryAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(
                        businessId, category, selected.atDay(1), selected.atEndOfMonth());
        return expenses.stream().map(ExpenseResponse::from).toList();
    }

    @Override
    public List<String> months(String email) {
        return expenseRepository.findDistinctExpenseDatesByBusinessId(requireBusinessId(email)).stream()
                .map(YearMonth::from)
                .distinct()
                .sorted(Comparator.reverseOrder())
                .map(YearMonth::toString)
                .toList();
    }

    @Override
    public List<InventoryExpenseOption> inventoryOptions(String email) {
        return inventoryRepository.findByBusinessIdOrderByNameAscIdAsc(requireBusinessId(email))
                .stream().map(InventoryExpenseOption::from).toList();
    }

    @Override
    @Transactional
    public ExpenseResponse createInventory(String email, CreateInventoryExpenseRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = authRepository.findUserByEmailAndEnabled(email, true)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found."))
                .getId();
        if (request.purchaseDate().getYear() < 1900 || request.purchaseDate().getYear() > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Purchase date must be between years 1900 and 9999.");
        }
        var item = inventoryRepository.findByIdAndBusinessId(request.inventoryItemId(), businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item was not found."));
        if (item.getQuantity().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected inventory item must have a positive quantity.");
        }
        BigDecimal amount = item.getQuantity().multiply(request.unitCost()).setScale(2, RoundingMode.HALF_UP);
        if (amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Calculated total must be between 0.01 and 9999999999999.99.");
        }
        Expense expense = new Expense();
        expense.setBusinessId(businessId);
        expense.setUserId(userId);
        expense.setCategory(ExpenseCategory.INVENTORY);
        expense.setInventoryItemId(item.getId());
        expense.setName(item.getName());
        expense.setQuantity(item.getQuantity());
        expense.setUnitCost(request.unitCost().setScale(2, RoundingMode.UNNECESSARY));
        expense.setAmount(amount);
        expense.setExpenseDate(request.purchaseDate());
        return ExpenseResponse.from(expenseRepository.saveAndFlush(expense));
    }

    @Override
    @Transactional
    public void update(String email, Long id, ExpenseCategory category, UpdateExpenseRequest request) {
        Expense expense = expenseRepository.findByIdAndBusinessIdAndCategory(id, requireBusinessId(email), category)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense was not found."));
        if (request.expenseDate().getYear() < 1900 || request.expenseDate().getYear() > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date must be between years 1900 and 9999.");
        }

        switch (category) {
            case INVENTORY -> {
                if (request.unitCost() == null || request.amount() != null || request.description() != null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a unit cost and purchase date.");
                }
                BigDecimal amount = expense.getQuantity().multiply(request.unitCost()).setScale(2, RoundingMode.HALF_UP);
                if (amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT) > 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Calculated total must be between 0.01 and 9999999999999.99.");
                }
                expense.setUnitCost(request.unitCost().setScale(2, RoundingMode.UNNECESSARY));
                expense.setAmount(amount);
            }
            case MAINTENANCE -> {
                if (request.amount() == null || request.unitCost() != null ||
                        request.description() == null || request.description().isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide an amount, description and repair date.");
                }
                expense.setAmount(request.amount().setScale(2, RoundingMode.UNNECESSARY));
                expense.setDescription(request.description().strip());
            }
            case OTHERS -> {
                if (request.amount() == null || request.unitCost() != null || request.description() != null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide an amount and date.");
                }
                expense.setAmount(request.amount().setScale(2, RoundingMode.UNNECESSARY));
            }
        }
        // A maintenance expense's repair date comes from the Analysis page and is not editable here.
        if (category != ExpenseCategory.MAINTENANCE) {
            expense.setExpenseDate(request.expenseDate());
        }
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
