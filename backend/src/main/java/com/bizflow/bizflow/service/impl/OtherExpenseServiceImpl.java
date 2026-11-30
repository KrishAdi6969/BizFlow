package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.CreateOtherExpenseRequest;
import com.bizflow.bizflow.dto.OtherExpenseResponse;
import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import com.bizflow.bizflow.service.OtherExpenseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OtherExpenseServiceImpl implements OtherExpenseService {
    private static final ExpenseCategory CATEGORY = ExpenseCategory.OTHERS;
    private final ExpenseRepository expenseRepository;
    private final AuthRepository authRepository;

    @Override
    @Transactional
    public OtherExpenseResponse create(String email, CreateOtherExpenseRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = authRepository.findUserByEmailAndEnabled(email, true)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found."))
                .getId();
        if (request.expenseDate().getYear() < 1900 || request.expenseDate().getYear() > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date must be between years 1900 and 9999.");
        }
        Expense expense = new Expense();
        expense.setBusinessId(businessId);
        expense.setUserId(userId);
        expense.setCategory(CATEGORY);
        expense.setName(request.name());
        expense.setDescription(request.description());
        expense.setAmount(request.amount().setScale(2, RoundingMode.UNNECESSARY));
        expense.setExpenseDate(request.expenseDate());
        return OtherExpenseResponse.from(expenseRepository.saveAndFlush(expense));
    }

    @Override
    public List<OtherExpenseResponse> list(String email, String month) {
        Long businessId = requireBusinessId(email);
        YearMonth selected = ExpenseMonth.parse(month);
        List<Expense> expenses = selected == null
                ? expenseRepository.findByBusinessIdAndCategoryOrderByExpenseDateDescIdDesc(businessId, CATEGORY)
                : expenseRepository.findByBusinessIdAndCategoryAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(
                        businessId, CATEGORY, selected.atDay(1), selected.atEndOfMonth());
        return expenses.stream().map(OtherExpenseResponse::from).toList();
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
