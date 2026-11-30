package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.EquipmentRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import com.bizflow.bizflow.repository.InventoryItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Story: filter expenses by month. */
@ExtendWith(MockitoExtension.class)
class ExpenseMonthFilterTest {
    private static final String EMAIL = "owner@example.com";
    private static final long BUSINESS_ID = 7L;

    @Mock ExpenseRepository expenseRepository;
    @Mock AuthRepository authRepository;
    @Mock InventoryItemRepository inventoryRepository;
    @Mock EquipmentRepository equipmentRepository;
    private ExpenseServiceImpl expenseService;
    private OtherExpenseServiceImpl otherExpenseService;

    @BeforeEach
    void setUp() {
        expenseService = new ExpenseServiceImpl(inventoryRepository, expenseRepository, authRepository, equipmentRepository);
        otherExpenseService = new OtherExpenseServiceImpl(expenseRepository, authRepository);
    }

    @Test
    void maintenanceListIsLimitedToTheFirstAndLastDayOfTheSelectedMonth() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(expenseRepository.findByBusinessIdAndCategoryAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(
                BUSINESS_ID, ExpenseCategory.MAINTENANCE, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28)))
                .thenReturn(List.of(expense(ExpenseCategory.MAINTENANCE, LocalDate.of(2026, 2, 14))));

        assertThat(expenseService.list(EMAIL, ExpenseCategory.MAINTENANCE, "2026-02"))
                .singleElement()
                .satisfies(response -> assertThat(response.month()).isEqualTo("2026-02"));
    }

    @Test
    void othersListIsLimitedToTheSelectedMonth() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(expenseRepository.findByBusinessIdAndCategoryAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(
                BUSINESS_ID, ExpenseCategory.OTHERS, LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31)))
                .thenReturn(List.of(expense(ExpenseCategory.OTHERS, LocalDate.of(2025, 12, 31))));

        assertThat(otherExpenseService.list(EMAIL, "2025-12"))
                .singleElement()
                .satisfies(response -> assertThat(response.expenseDate()).isEqualTo(LocalDate.of(2025, 12, 31)));
        verify(expenseRepository, never()).findByBusinessIdAndCategoryOrderByExpenseDateDescIdDesc(any(), any());
    }

    @Test
    void othersListReturnsEveryMonthWhenNoMonthIsSelected() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(expenseRepository.findByBusinessIdAndCategoryOrderByExpenseDateDescIdDesc(BUSINESS_ID, ExpenseCategory.OTHERS))
                .thenReturn(List.of(expense(ExpenseCategory.OTHERS, LocalDate.of(2026, 3, 1)),
                        expense(ExpenseCategory.OTHERS, LocalDate.of(2026, 1, 1))));

        assertThat(otherExpenseService.list(EMAIL, null)).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13", "2026-1", "26-01", "1899-12", "November"})
    void rejectsMalformedMonthsOnBothLists(String month) {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);

        assertThatThrownBy(() -> otherExpenseService.list(EMAIL, month))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> expenseService.list(EMAIL, ExpenseCategory.INVENTORY, month))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(expenseRepository);
    }

    @Test
    void monthsAreDistinctAndNewestFirstAcrossYears() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(expenseRepository.findDistinctExpenseDatesByBusinessId(BUSINESS_ID)).thenReturn(List.of(
                LocalDate.of(2026, 1, 5), LocalDate.of(2025, 12, 31), LocalDate.of(2026, 11, 2),
                LocalDate.of(2026, 1, 20), LocalDate.of(2025, 12, 1)));

        assertThat(expenseService.months(EMAIL)).containsExactly("2026-11", "2026-01", "2025-12");
    }

    @Test
    void monthsRequireABusinessMembership() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(null);

        assertThatThrownBy(() -> expenseService.months(EMAIL))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    private static Expense expense(ExpenseCategory category, LocalDate date) {
        Expense expense = new Expense();
        expense.setId(1L);
        expense.setBusinessId(BUSINESS_ID);
        expense.setUserId(3L);
        expense.setCategory(category);
        expense.setName("Oven");
        expense.setDescription("Service");
        expense.setEquipmentId(2L);
        expense.setAmount(new BigDecimal("10.00"));
        expense.setExpenseDate(date);
        expense.setCreatedAt(Timestamp.valueOf("2026-11-01 09:00:00"));
        return expense;
    }
}
