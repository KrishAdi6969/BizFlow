package com.bizflow.bizflow.equipment;

import com.bizflow.bizflow.service.expense.ExpenseService;
import com.bizflow.bizflow.dto.CreateMaintenanceExpenseRequest;
import com.bizflow.bizflow.dto.UpdateExpenseRequest;
import com.bizflow.bizflow.dto.UpdateRepairDateRequest;
import com.bizflow.bizflow.entity.Equipment;
import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.EquipmentRepository;
import com.bizflow.bizflow.repository.ExpenseRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Story: display the latest repair/maintenance date from the Analysis page on the Expense page. */
@ExtendWith(MockitoExtension.class)
class RepairDateTest {
    private static final String EMAIL = "owner@example.com";
    private static final long BUSINESS_ID = 7L;
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);
    private static final LocalDate REPAIRED = LocalDate.of(2026, 11, 15);

    @Mock EquipmentRepository equipmentRepository;
    @Mock AuthRepository authRepository;
    @Mock ExpenseRepository expenseRepository;
    @Mock InventoryRepository inventoryRepository;
    private EquipmentService equipmentService;
    private ExpenseService expenseService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        equipmentService = new EquipmentService(equipmentRepository, authRepository, clock);
        expenseService = new ExpenseService(inventoryRepository, expenseRepository, authRepository, equipmentRepository);
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
    }

    @Test
    void analysisPageRecordsTheLatestRepairDate() {
        Equipment oven = oven(null);
        when(equipmentRepository.findByIdAndBusinessId(10L, BUSINESS_ID)).thenReturn(Optional.of(oven));
        when(equipmentRepository.saveAndFlush(oven)).thenReturn(oven);

        var response = equipmentService.updateRepairDate(EMAIL, 10L, new UpdateRepairDateRequest(REPAIRED));

        assertThat(oven.getLastRepairDate()).isEqualTo(REPAIRED);
        assertThat(response.lastRepairDate()).isEqualTo(REPAIRED);
    }

    @Test
    void todayIsAllowedButAFutureOrPre1900RepairDateIsRejected() {
        Equipment oven = oven(null);
        when(equipmentRepository.findByIdAndBusinessId(10L, BUSINESS_ID)).thenReturn(Optional.of(oven));
        when(equipmentRepository.saveAndFlush(oven)).thenReturn(oven);
        equipmentService.updateRepairDate(EMAIL, 10L, new UpdateRepairDateRequest(TODAY));

        for (LocalDate invalid : List.of(TODAY.plusDays(1), LocalDate.of(1899, 12, 31))) {
            assertThatThrownBy(() -> equipmentService.updateRepairDate(EMAIL, 10L, new UpdateRepairDateRequest(invalid)))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        }
        assertThat(oven.getLastRepairDate()).isEqualTo(TODAY);
    }

    @Test
    void anotherBusinessesEquipmentCannotBeUpdated() {
        when(equipmentRepository.findByIdAndBusinessId(99L, BUSINESS_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> equipmentService.updateRepairDate(EMAIL, 99L, new UpdateRepairDateRequest(REPAIRED)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(equipmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void expensePageEquipmentOptionsCarryTheLatestRepairDate() {
        when(equipmentRepository.findByBusinessIdOrderByCreatedAtDescIdDesc(BUSINESS_ID))
                .thenReturn(List.of(oven(REPAIRED)));

        assertThat(expenseService.equipmentOptions(EMAIL))
                .singleElement()
                .satisfies(option -> assertThat(option.lastRepairDate()).isEqualTo(REPAIRED));
    }

    @Test
    void maintenanceExpenseIsDatedTheDayItIsEnteredNotTheRepairDate() {
        givenActiveUser();
        when(equipmentRepository.findByIdAndBusinessId(10L, BUSINESS_ID)).thenReturn(Optional.of(oven(REPAIRED)));
        when(expenseRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            Expense expense = invocation.getArgument(0);
            expense.setId(1L);
            expense.setCreatedAt(Timestamp.valueOf("2026-11-30 09:00:00"));
            return expense;
        });

        var response = expenseService.createMaintenance(EMAIL,
                new CreateMaintenanceExpenseRequest(10L, new BigDecimal("80.00"), "Replaced belt"));

        assertThat(response.expenseDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void maintenanceExpenseIsSavedWithoutARecordedRepairDate() {
        givenActiveUser();
        when(equipmentRepository.findByIdAndBusinessId(10L, BUSINESS_ID)).thenReturn(Optional.of(oven(null)));
        when(expenseRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            Expense expense = invocation.getArgument(0);
            expense.setId(1L);
            expense.setCreatedAt(Timestamp.valueOf("2026-11-30 09:00:00"));
            return expense;
        });

        var response = expenseService.createMaintenance(EMAIL,
                new CreateMaintenanceExpenseRequest(10L, new BigDecimal("80.00"), "Replaced belt"));

        assertThat(response.expenseDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void editingAMaintenanceExpenseKeepsItsRepairDate() {
        Expense expense = new Expense();
        expense.setCategory(ExpenseCategory.MAINTENANCE);
        expense.setExpenseDate(REPAIRED);
        when(expenseRepository.findByIdAndBusinessIdAndCategory(1L, BUSINESS_ID, ExpenseCategory.MAINTENANCE))
                .thenReturn(Optional.of(expense));

        expenseService.update(EMAIL, 1L, ExpenseCategory.MAINTENANCE,
                new UpdateExpenseRequest(LocalDate.of(2026, 1, 1), null, new BigDecimal("95.00"), "Replaced belt"));

        assertThat(expense.getExpenseDate()).isEqualTo(REPAIRED);
        assertThat(expense.getAmount()).isEqualByComparingTo("95.00");
    }

    private void givenActiveUser() {
        User user = new User();
        user.setId(3L);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user));
    }

    private static Equipment oven(LocalDate lastRepairDate) {
        Equipment equipment = new Equipment();
        equipment.setId(10L);
        equipment.setBusinessId(BUSINESS_ID);
        equipment.setName("Oven");
        equipment.setCompany("Samsung");
        equipment.setCost(new BigDecimal("1200.00"));
        equipment.setUserId(3L);
        equipment.setCreatedAt(Timestamp.valueOf("2026-10-01 09:00:00"));
        equipment.setLastRepairDate(lastRepairDate);
        return equipment;
    }
}
