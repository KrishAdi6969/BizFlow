package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.CreateOtherExpenseRequest;
import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtherExpenseServiceImplTest {
    private static final String EMAIL = "member@example.com";
    private static final long BUSINESS_ID = 7L;
    private static final LocalDate DATE = LocalDate.of(2024, 2, 29);
    @Mock ExpenseRepository expenses;
    @Mock AuthRepository auth;
    @InjectMocks OtherExpenseServiceImpl service;

    @Test
    void createsAnOtherExpenseWithNormalizedFields() {
        stubMember();
        when(expenses.saveAndFlush(any(Expense.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var saved = service.create(EMAIL, new CreateOtherExpenseRequest(" Utilities ", " Power ", BigDecimal.TEN, DATE));
        assertThat(saved.category()).isEqualTo("OTHERS");
        assertThat(saved.name()).isEqualTo("Utilities");
        assertThat(saved.description()).isEqualTo("Power");
        assertThat(saved.amount()).isEqualTo(new BigDecimal("10.00"));
        assertThat(saved.userId()).isEqualTo(4L);
    }

    @ParameterizedTest
    @ValueSource(ints = {1899, 10000})
    void rejectsOutOfRangeDates(int year) {
        stubMember();
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.create(EMAIL,
                new CreateOtherExpenseRequest("Utilities", "Power", BigDecimal.ONE, LocalDate.of(year, 1, 1))));
        verifyNoInteractions(expenses);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-0.01"})
    void validatesNonPositiveAmountsAtTheRequestBoundary(String amount) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var errors = factory.getValidator().validate(
                    new CreateOtherExpenseRequest("Utilities", "Power", new BigDecimal(amount), DATE));
            assertThat(errors).singleElement().satisfies(error ->
                    assertThat(error.getPropertyPath().toString()).isEqualTo("amount"));
        }
    }

    @Test
    void appliesOptionalMonthFilterAndMapsExpenses() {
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        Expense expense = new Expense();
        expense.setCategory(ExpenseCategory.OTHERS);
        expense.setExpenseDate(DATE);
        when(expenses.findByBusinessIdAndCategoryAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(
                BUSINESS_ID, ExpenseCategory.OTHERS, DATE.withDayOfMonth(1), DATE)).thenReturn(List.of(expense));

        assertThat(service.list(EMAIL, "2024-02")).singleElement().satisfies(
                response -> assertThat(response.expenseDate()).isEqualTo(DATE));
        assertThat(service.list(EMAIL, null)).isEmpty();
        verify(expenses).findByBusinessIdAndCategoryOrderByExpenseDateDescIdDesc(BUSINESS_ID, ExpenseCategory.OTHERS);
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.list(EMAIL, "2024-00"));
    }

    @Test
    void rejectsMissingAuthenticationOrMembership() {
        assertStatus(HttpStatus.UNAUTHORIZED, () -> service.list(null, null));
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(null);
        assertStatus(HttpStatus.FORBIDDEN, () -> service.list(EMAIL, null));
        verifyNoInteractions(expenses);
    }

    private void stubMember() {
        User user = new User();
        user.setId(4L);
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(auth.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user));
    }

    private static void assertStatus(HttpStatus status, Runnable operation) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(ResponseStatusException.class,
                error -> assertThat(error.getStatusCode()).isEqualTo(status));
    }
}
