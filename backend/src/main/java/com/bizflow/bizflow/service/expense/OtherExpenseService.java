package com.bizflow.bizflow.service.expense;

import com.bizflow.bizflow.dto.CreateOtherExpenseRequest;
import com.bizflow.bizflow.dto.OtherExpenseResponse;
import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service("otherExpenseServiceImpl")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OtherExpenseService {
    private static final int AMOUNT_SCALE = 2;
    private static final int EARLIEST_EXPENSE_YEAR = 1900;
    private static final int LATEST_EXPENSE_YEAR = 9999;

    private static final ExpenseCategory CATEGORY = ExpenseCategory.OTHERS;
    private final ExpenseRepository expenseRepository;
    private final AuthRepository authRepository;

    @Transactional
    public OtherExpenseResponse create(String email, CreateOtherExpenseRequest request) {
        Long businessId = requireBusinessId(email);
        var matchingUser = authRepository.findUserByEmailAndEnabled(email, true);
        if (matchingUser.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found.");
        }
        var user = matchingUser.get();
        Long userId = user.getId();
        if (request.expenseDate().getYear() < EARLIEST_EXPENSE_YEAR || request.expenseDate().getYear() > LATEST_EXPENSE_YEAR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date must be between years 1900 and 9999.");
        }
        Expense expense = new Expense();
        expense.setBusinessId(businessId);
        expense.setUserId(userId);
        expense.setCategory(CATEGORY);
        expense.setName(request.name());
        expense.setDescription(request.description());
        expense.setAmount(request.amount().setScale(AMOUNT_SCALE, RoundingMode.UNNECESSARY));
        expense.setExpenseDate(request.expenseDate());
        return OtherExpenseResponse.from(expenseRepository.saveAndFlush(expense));
    }

    public List<OtherExpenseResponse> list(String email, String month) {
        Long businessId = requireBusinessId(email);
        YearMonth selected = ExpenseMonth.parse(month);
        List<Expense> expenses;
        if (selected == null) {
            expenses = expenseRepository.findNewest(businessId, CATEGORY);
        } else {
            LocalDate first = selected.atDay(1);
            LocalDate last = selected.atEndOfMonth();
            expenses = expenseRepository.findDuring(businessId, CATEGORY, first, last);
        }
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
