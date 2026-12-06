package com.bizflow.bizflow.service;

import com.bizflow.bizflow.service.expense.OtherExpenseService;
import com.bizflow.bizflow.service.expense.ExpenseService;
import com.bizflow.bizflow.dto.CreateOtherExpenseRequest;
import com.bizflow.bizflow.dto.OtherExpenseResponse;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Story: filter expenses by month, against the real database. */
@SpringBootTest
@Transactional
class ExpenseMonthPersistenceTest {
    @Autowired OtherExpenseService otherExpenseService;
    @Autowired ExpenseService expenseService;
    @Autowired AuthRepository authRepository;
    @Autowired BusinessRepository businessRepository;
    @Autowired StaffRepository staffRepository;

    @Test
    void selectingAMonthShowsOnlyThatMonthsExpensesForTheBusiness() {
        User owner = createMember();
        add(owner, "Rent", LocalDate.of(2025, 12, 31));
        add(owner, "Internet", LocalDate.of(2026, 1, 1));
        add(owner, "Cleaning", LocalDate.of(2026, 1, 31));
        add(owner, "Transport", LocalDate.of(2026, 2, 1));
        // Another business's January expense must not leak in
        add(createMember(), "Other business", LocalDate.of(2026, 1, 15));

        assertThat(otherExpenseService.list(owner.getEmail(), "2026-01"))
                .extracting(OtherExpenseResponse::name)
                .containsExactly("Cleaning", "Internet");
        assertThat(otherExpenseService.list(owner.getEmail(), "2026-03")).isEmpty();
        assertThat(otherExpenseService.list(owner.getEmail(), null)).hasSize(4);
        assertThat(expenseService.months(owner.getEmail())).containsExactly("2026-02", "2026-01", "2025-12");
    }

    private void add(User user, String name, LocalDate date) {
        otherExpenseService.create(user.getEmail(),
                new CreateOtherExpenseRequest(name, name + " expense", new BigDecimal("12.50"), date));
    }

    private User createMember() {
        User user = new User();
        user.setEmail("expense-month-" + UUID.randomUUID() + "@example.com");
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        user = authRepository.saveAndFlush(user);
        Business business = businessRepository.saveAndFlush(
                Business.builder().name("Expense month integration test").build());
        Staff staff = Staff.builder().firstName("Test").lastName("User").userId(user.getId()).build();
        staff.setBusinessId(business.getId());
        staffRepository.saveAndFlush(staff);
        return user;
    }
}
