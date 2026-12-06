package com.bizflow.bizflow.service.expense;

import com.bizflow.bizflow.dto.*;
import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.EquipmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

@Service("expenseServiceImpl")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExpenseService {
    private static final int MIN_EXPENSE_YEAR = 1900;
    private static final int MAX_EXPENSE_YEAR = 9999;
    private static final int MONEY_SCALE = 2;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");
    private final InventoryRepository inventoryRepository;
    private final ExpenseRepository expenseRepository;
    private final AuthRepository authRepository;
    private final EquipmentRepository equipmentRepository;

    public List<EquipmentExpenseOption> equipmentOptions(String email) {
        Long businessId = requireBusinessId(email);
        var equipment = equipmentRepository.findByBusinessIdOrderByCreatedAtDescIdDesc(businessId);
        return equipment.stream().map(EquipmentExpenseOption::from).toList();
    }

    @Transactional
    public ExpenseResponse createMaintenance(String email, CreateMaintenanceExpenseRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = requireActiveUserId(email);
        var matchingEquipment = equipmentRepository.findByIdAndBusinessId(request.equipmentId(), businessId);
        if (matchingEquipment.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Equipment was not found.");
        }
        var equipment = matchingEquipment.get();
        // The repair date is not editable on the Expense page: it always comes from the Analysis page.
        if (equipment.getLastRepairDate() == null) {
            String message = "Record the latest repair date for this equipment on the Analysis page first.";
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        Expense expense = new Expense();
        expense.setBusinessId(businessId);
        expense.setUserId(userId);
        expense.setCategory(ExpenseCategory.MAINTENANCE);
        expense.setEquipmentId(equipment.getId());
        expense.setName(equipment.getName());
        expense.setDescription(request.description());
        expense.setAmount(request.amount().setScale(MONEY_SCALE, RoundingMode.UNNECESSARY));
        expense.setExpenseDate(equipment.getLastRepairDate());
        return ExpenseResponse.from(expenseRepository.saveAndFlush(expense));
    }

    public List<ExpenseResponse> list(String email, ExpenseCategory category, String month) {
        Long businessId = requireBusinessId(email);
        if (category == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expense category is required.");
        }
        YearMonth selected = ExpenseMonth.parse(month);
        List<Expense> expenses;
        if (selected == null) {
            expenses = expenseRepository.findNewest(businessId, category);
        } else {
            LocalDate first = selected.atDay(1);
            LocalDate last = selected.atEndOfMonth();
            expenses = expenseRepository.findDuring(businessId, category, first, last);
        }
        return expenses.stream().map(ExpenseResponse::from).toList();
    }

    public List<String> months(String email) {
        Long businessId = requireBusinessId(email);
        var dates = expenseRepository.findDistinctExpenseDatesByBusinessId(businessId);
        var months = dates.stream().map(YearMonth::from).distinct();
        return months.sorted(Comparator.reverseOrder()).map(YearMonth::toString).toList();
    }

    public List<InventoryExpenseOption> inventoryOptions(String email) {
        Long businessId = requireBusinessId(email);
        return List.copyOf(inventoryRepository.findExpenseOptions(businessId));
    }

    @Transactional
    public ExpenseResponse createInventory(String email, CreateInventoryExpenseRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = requireActiveUserId(email);
        if (isOutsideExpenseDateRange(request.purchaseDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Purchase date must be between years 1900 and 9999.");
        }
        var matchingItem = inventoryRepository.findExpenseOption(request.inventoryItemId(), businessId);
        if (matchingItem.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory item was not found.");
        }
        var item = matchingItem.get();
        if (item.quantity().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected inventory item must have a positive quantity.");
        }
        BigDecimal amount = inventoryAmount(item.quantity(), request.unitCost());
        Expense expense = new Expense();
        expense.setBusinessId(businessId);
        expense.setUserId(userId);
        expense.setCategory(ExpenseCategory.INVENTORY);
        expense.setInventoryItemId(item.id());
        expense.setName(item.name());
        expense.setQuantity(item.quantity());
        expense.setUnitCost(request.unitCost().setScale(MONEY_SCALE, RoundingMode.UNNECESSARY));
        expense.setAmount(amount);
        expense.setExpenseDate(request.purchaseDate());
        return ExpenseResponse.from(expenseRepository.saveAndFlush(expense));
    }

    @Transactional
    public void update(String email, Long id, ExpenseCategory category, UpdateExpenseRequest request) {
        Long businessId = requireBusinessId(email);
        var matchingExpense = expenseRepository.findByIdAndBusinessIdAndCategory(id, businessId, category);
        if (matchingExpense.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense was not found.");
        }
        Expense expense = matchingExpense.get();
        if (isOutsideExpenseDateRange(request.expenseDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date must be between years 1900 and 9999.");
        }

        switch (category) {
            case INVENTORY -> updateInventory(expense, request);
            case MAINTENANCE -> updateMaintenance(expense, request);
            case OTHERS -> updateOther(expense, request);
            default -> throw new IllegalArgumentException("Unsupported expense category: " + category);
        }
        if (category.allowsExpenseDateEdit()) {
            expense.setExpenseDate(request.expenseDate());
        }
    }

    private static void updateInventory(Expense expense, UpdateExpenseRequest request) {
        if (!hasInventoryUpdateFields(request)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a unit cost and purchase date.");
        }
        BigDecimal unitCost = request.unitCost();
        BigDecimal amount = inventoryAmount(expense.getQuantity(), unitCost);
        expense.setUnitCost(unitCost.setScale(MONEY_SCALE, RoundingMode.UNNECESSARY));
        expense.setAmount(amount);
    }

    private static void updateMaintenance(Expense expense, UpdateExpenseRequest request) {
        if (!hasMaintenanceUpdateFields(request)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Provide an amount, description and repair date.");
        }
        expense.setAmount(request.amount().setScale(MONEY_SCALE, RoundingMode.UNNECESSARY));
        expense.setDescription(request.description().strip());
    }

    private static void updateOther(Expense expense, UpdateExpenseRequest request) {
        if (!hasOtherUpdateFields(request)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide an amount and date.");
        }
        expense.setAmount(request.amount().setScale(MONEY_SCALE, RoundingMode.UNNECESSARY));
    }

    private static BigDecimal inventoryAmount(BigDecimal quantity, BigDecimal unitCost) {
        BigDecimal total = quantity.multiply(unitCost).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        if (total.signum() <= 0 || total.compareTo(MAX_AMOUNT) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Calculated total must be between 0.01 and 9999999999999.99.");
        }
        return total;
    }

    private Long requireActiveUserId(String email) {
        var activeUser = authRepository.findUserByEmailAndEnabled(email, true);
        if (activeUser.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found.");
        }
        return activeUser.get().getId();
    }

    private static boolean isOutsideExpenseDateRange(LocalDate date) {
        return date.getYear() < MIN_EXPENSE_YEAR || date.getYear() > MAX_EXPENSE_YEAR;
    }

    private static boolean hasInventoryUpdateFields(UpdateExpenseRequest request) {
        return request.unitCost() != null && request.amount() == null && request.description() == null;
    }

    private static boolean hasMaintenanceUpdateFields(UpdateExpenseRequest request) {
        String description = request.description();
        boolean hasDescription = description != null && !description.isBlank();
        return request.amount() != null && request.unitCost() == null && hasDescription;
    }

    private static boolean hasOtherUpdateFields(UpdateExpenseRequest request) {
        return request.amount() != null && request.unitCost() == null && request.description() == null;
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
