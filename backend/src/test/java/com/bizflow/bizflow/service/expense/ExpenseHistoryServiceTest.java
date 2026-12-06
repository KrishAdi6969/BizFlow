package com.bizflow.bizflow.service.expense;

import com.bizflow.bizflow.dto.CategoryDto;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseHistoryServiceTest {
    private static final String EMAIL = "member@example.com";
    private static final long BUSINESS_ID = 7L;
    private static final LocalDate DATE = LocalDate.of(2024, 2, 14);
    @Mock ExpenseRepository expenses;
    @Mock AuthRepository auth;
    @InjectMocks ExpenseHistoryService service;

    @Test
    void sumsCategoryTotalsAcrossTheEntireMonthIncludingLeapDay() {
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(expenses.getHistoryDetails(BUSINESS_ID, DATE.withDayOfMonth(1), DATE.withDayOfMonth(29))).thenReturn(List.of(
                new CategoryDto(ExpenseCategory.OTHERS, new BigDecimal("10.25")),
                new CategoryDto(ExpenseCategory.MAINTENANCE, new BigDecimal("4.75")),
                new CategoryDto(ExpenseCategory.INVENTORY, null)));

        var result = service.getExpenseHistory(EMAIL, DATE);

        assertThat(result.month()).isEqualTo("February 2024");
        assertThat(result.amount()).isEqualByComparingTo("15.00");
        assertThat(result.category()).hasSize(3).containsEntry("INVENTORY", BigDecimal.ZERO);
    }

    @Test
    void rejectsRequestsWithoutAnAuthenticatedBusinessOrDate() {
        assertStatus(HttpStatus.UNAUTHORIZED, () -> service.getExpenseHistory(" ", DATE));
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(null);
        assertStatus(HttpStatus.FORBIDDEN, () -> service.getExpenseHistory(EMAIL, DATE));
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.getExpenseHistory(EMAIL, null));
        verifyNoInteractions(expenses);
    }

    private static void assertStatus(HttpStatus status, Runnable operation) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(ResponseStatusException.class,
                error -> assertThat(error.getStatusCode()).isEqualTo(status));
    }
}
