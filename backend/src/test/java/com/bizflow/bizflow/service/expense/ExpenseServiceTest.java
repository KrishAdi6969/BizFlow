package com.bizflow.bizflow.service.expense;

import com.bizflow.bizflow.dto.CreateInventoryExpenseRequest;
import com.bizflow.bizflow.dto.CreateMaintenanceExpenseRequest;
import com.bizflow.bizflow.dto.UpdateExpenseRequest;
import com.bizflow.bizflow.entity.Equipment;
import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.dto.InventoryExpenseOption;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.EquipmentRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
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
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {
    private static final String EMAIL = "member@example.com";
    private static final long BUSINESS_ID = 7L;
    private static final long ITEM_ID = 12L;
    private static final LocalDate DATE = LocalDate.of(2026, 2, 15);

    @Mock InventoryRepository inventory;
    @Mock ExpenseRepository expenses;
    @Mock AuthRepository auth;
    @Mock EquipmentRepository equipment;
    @InjectMocks ExpenseService service;

    @Test
    void createsInventoryExpenseWithRoundedTotal() {
        stubMember();
        InventoryExpenseOption item = new InventoryExpenseOption(ITEM_ID, "Flour", new BigDecimal("2.125"));
        when(inventory.findExpenseOption(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(item));
        stubSave();

        var report = service.createInventory(EMAIL, new CreateInventoryExpenseRequest(ITEM_ID, new BigDecimal("2.50"), DATE));

        assertThat(report.amount()).isEqualTo(new BigDecimal("5.31"));
        assertThat(report.inventoryItemId()).isEqualTo(ITEM_ID);
        assertThat(report.expenseDate()).isEqualTo(DATE);
        assertThat(report.userId()).isEqualTo(4L);
    }

    @Test
    void createsMaintenanceExpenseDatedTodayEvenWhenEquipmentHasARepairDate() {
        stubMember();
        Equipment entry = mock(Equipment.class);
        when(entry.getId()).thenReturn(ITEM_ID);
        when(entry.getName()).thenReturn("Oven");
        lenient().when(entry.getLastRepairDate()).thenReturn(DATE);
        when(equipment.findByIdAndBusinessId(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(entry));
        stubSave();

        LocalDate before = LocalDate.now();
        var report = service.createMaintenance(EMAIL, new CreateMaintenanceExpenseRequest(ITEM_ID, BigDecimal.TEN, "Repair"));

        assertThat(report.equipmentId()).isEqualTo(ITEM_ID);
        assertThat(report.amount()).isEqualTo(new BigDecimal("10.00"));
        assertThat(report.expenseDate()).isBetween(before, LocalDate.now());
    }

    @Test
    void rejectsMissingInventoryAndEquipment() {
        stubMember();
        when(inventory.findExpenseOption(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.empty());
        when(equipment.findByIdAndBusinessId(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.empty());

        assertStatus(HttpStatus.NOT_FOUND, () -> service.createInventory(EMAIL,
                new CreateInventoryExpenseRequest(ITEM_ID, BigDecimal.ONE, DATE)));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.createMaintenance(EMAIL,
                new CreateMaintenanceExpenseRequest(ITEM_ID, BigDecimal.ONE, "Repair")));
        verifyNoInteractions(expenses);
    }

    @Test
    void createsMaintenanceExpenseDatedTodayWhenEquipmentHasNoRepairDate() {
        stubMember();
        Equipment entry = mock(Equipment.class);
        when(entry.getId()).thenReturn(ITEM_ID);
        when(entry.getName()).thenReturn("Oven");
        when(equipment.findByIdAndBusinessId(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(entry));
        stubSave();

        LocalDate before = LocalDate.now();
        var report = service.createMaintenance(EMAIL, new CreateMaintenanceExpenseRequest(ITEM_ID, BigDecimal.ONE, "Repair"));

        assertThat(report.equipmentId()).isEqualTo(ITEM_ID);
        assertThat(report.expenseDate()).isBetween(before, LocalDate.now());
    }

    @ParameterizedTest
    @ValueSource(ints = {1899, 10000})
    void rejectsOutOfRangePurchaseDates(int year) {
        stubMember();
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.createInventory(EMAIL,
                new CreateInventoryExpenseRequest(ITEM_ID, BigDecimal.ONE, LocalDate.of(year, 1, 1))));
        verifyNoInteractions(inventory, expenses);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "9999999999999.99"})
    void rejectsInvalidCalculatedTotals(String cost) {
        stubMember();
        InventoryExpenseOption item = new InventoryExpenseOption(ITEM_ID, "Flour", BigDecimal.valueOf(2));
        when(inventory.findExpenseOption(ITEM_ID, BUSINESS_ID)).thenReturn(Optional.of(item));

        assertStatus(HttpStatus.BAD_REQUEST, () -> service.createInventory(EMAIL,
                new CreateInventoryExpenseRequest(ITEM_ID, new BigDecimal(cost), DATE)));
        verifyNoInteractions(expenses);
    }

    @Test
    void updatesAmountsAndPreservesTheMaintenanceRepairDate() {
        Expense inventoryExpense = stubExpense(ExpenseCategory.INVENTORY);
        inventoryExpense.setQuantity(BigDecimal.valueOf(2));
        Expense maintenance = stubExpense(ExpenseCategory.MAINTENANCE);
        Expense other = stubExpense(ExpenseCategory.OTHERS);
        LocalDate newDate = DATE.plusDays(1);

        service.update(EMAIL, ITEM_ID, ExpenseCategory.INVENTORY, new UpdateExpenseRequest(newDate, BigDecimal.TEN, null, null));
        service.update(EMAIL, ITEM_ID, ExpenseCategory.MAINTENANCE, new UpdateExpenseRequest(newDate, null, BigDecimal.ONE, "  Repair  "));
        service.update(EMAIL, ITEM_ID, ExpenseCategory.OTHERS, new UpdateExpenseRequest(newDate, null, BigDecimal.TEN, null));

        assertThat(inventoryExpense.getAmount()).isEqualTo(new BigDecimal("20.00"));
        assertThat(inventoryExpense.getExpenseDate()).isEqualTo(newDate);
        assertThat(maintenance.getDescription()).isEqualTo("Repair");
        assertThat(maintenance.getExpenseDate()).isEqualTo(DATE);
        assertThat(other.getAmount()).isEqualTo(new BigDecimal("10.00"));
        assertThat(other.getExpenseDate()).isEqualTo(newDate);
    }

    @ParameterizedTest
    @ValueSource(ints = {1899, 10000})
    void rejectsOutOfRangeUpdateDates(int year) {
        stubExpense(ExpenseCategory.OTHERS);
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.update(EMAIL, ITEM_ID, ExpenseCategory.OTHERS,
                new UpdateExpenseRequest(LocalDate.of(year, 1, 1), null, BigDecimal.ONE, null)));
    }

    @Test
    void rejectsFieldsThatDoNotMatchTheExpenseCategory() {
        for (ExpenseCategory category : ExpenseCategory.values()) {
            stubExpense(category);
            assertStatus(HttpStatus.BAD_REQUEST, () -> service.update(EMAIL, ITEM_ID, category,
                    new UpdateExpenseRequest(DATE, null, null, null)));
        }
    }

    @Test
    void listsExpensesWithAndWithoutAMonthAndSortsDistinctMonths() {
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(expenses.findDistinctExpenseDatesByBusinessId(BUSINESS_ID))
                .thenReturn(List.of(DATE, DATE.plusDays(1), DATE.plusMonths(1)));

        assertThat(service.months(EMAIL)).containsExactly("2026-03", "2026-02");
        assertThat(service.list(EMAIL, ExpenseCategory.OTHERS, null)).isEmpty();
        assertThat(service.list(EMAIL, ExpenseCategory.OTHERS, "2026-02")).isEmpty();
        verify(expenses).findNewest(BUSINESS_ID, ExpenseCategory.OTHERS);
        verify(expenses).findDuring(
                BUSINESS_ID, ExpenseCategory.OTHERS, DATE.withDayOfMonth(1), DATE.withDayOfMonth(28));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1899-12", "10000-01", "2026-13", "26-02", "2026-2"})
    void rejectsInvalidMonthFilters(String month) {
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.list(EMAIL, ExpenseCategory.OTHERS, month));
        verifyNoInteractions(expenses);
    }

    @Test
    void loadsOptionsScopedToTheBusiness() {
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        assertThat(service.inventoryOptions(EMAIL)).isEmpty();
        assertThat(service.equipmentOptions(EMAIL)).isEmpty();
        verify(inventory).findExpenseOptions(BUSINESS_ID);
        verify(equipment).findByBusinessIdOrderByCreatedAtDescIdDesc(BUSINESS_ID);
    }

    @Test
    void rejectsMissingAuthenticationOrMembership() {
        assertStatus(HttpStatus.UNAUTHORIZED, () -> service.months(" "));
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(null);
        assertStatus(HttpStatus.FORBIDDEN, () -> service.months(EMAIL));
        verifyNoInteractions(expenses);
    }

    private Expense stubExpense(ExpenseCategory category) {
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        Expense expense = new Expense();
        expense.setExpenseDate(DATE);
        when(expenses.findByIdAndBusinessIdAndCategory(ITEM_ID, BUSINESS_ID, category)).thenReturn(Optional.of(expense));
        return expense;
    }

    private void stubMember() {
        User user = new User();
        user.setId(4L);
        when(auth.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        when(auth.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user));
    }

    private void stubSave() {
        when(expenses.saveAndFlush(any(Expense.class))).thenAnswer(invocation -> {
            Expense expense = invocation.getArgument(0);
            expense.setCreatedAt(Timestamp.from(Instant.parse("2026-02-16T00:00:00Z")));
            return expense;
        });
    }

    private static void assertStatus(HttpStatus status, Runnable operation) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(ResponseStatusException.class,
                error -> assertThat(error.getStatusCode()).isEqualTo(status));
    }
}
