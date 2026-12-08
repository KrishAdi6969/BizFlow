package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.CreateInventoryExpenseRequest;
import com.bizflow.bizflow.dto.CreateMaintenanceExpenseRequest;
import com.bizflow.bizflow.dto.CreateOtherExpenseRequest;
import com.bizflow.bizflow.dto.UpdateExpenseRequest;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.exception.handler.ExpenseAndEquipmentExceptionHandler;
import com.bizflow.bizflow.service.expense.ExpenseService;
import com.bizflow.bizflow.service.expense.OtherExpenseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ExpenseControllerTest {
    private static final String PATH = "/api/v1/expenses";
    private static final String EMAIL = "member@example.com";
    private static final Principal MEMBER = () -> EMAIL;
    private static final LocalDate DATE = LocalDate.of(2026, 2, 15);
    private ExpenseService expenses;
    private OtherExpenseService otherExpenses;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        expenses = mock(ExpenseService.class);
        otherExpenses = mock(OtherExpenseService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ExpenseController(expenses), new OtherExpenseController(otherExpenses))
                .setControllerAdvice(new ExpenseAndEquipmentExceptionHandler()).build();
    }

    @Test
    void passesBusinessMemberAndFiltersToEachReadEndpoint() throws Exception {
        when(expenses.months(EMAIL)).thenReturn(List.of("2026-02"));

        mvc.perform(get(PATH).principal(MEMBER).param("category", "INVENTORY").param("month", "2026-02"))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get(PATH + "/others").principal(MEMBER))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get(PATH + "/months").principal(MEMBER))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0]").value("2026-02"));
        mvc.perform(get(PATH + "/options/equipment").principal(MEMBER)).andExpect(status().isOk());
        mvc.perform(get(PATH + "/options/inventory").principal(MEMBER)).andExpect(status().isOk());

        verify(expenses).list(EMAIL, ExpenseCategory.INVENTORY, "2026-02");
        verify(otherExpenses).list(EMAIL, null);
        verify(expenses).equipmentOptions(EMAIL);
        verify(expenses).inventoryOptions(EMAIL);
    }

    @Test
    void routesValidCreateAndUpdateRequestsToTheirServices() throws Exception {
        mvc.perform(post(PATH + "/inventory").principal(MEMBER).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"inventoryItemId":12,"unitCost":2.50,"purchaseDate":"2026-02-15"}
                                """))
                .andExpect(status().isCreated());
        mvc.perform(post(PATH + "/maintenance").principal(MEMBER).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":12,"amount":25,"description":"Repair"}
                                """))
                .andExpect(status().isCreated());
        mvc.perform(post(PATH + "/others").principal(MEMBER).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Utilities","description":"Power","amount":25,"expenseDate":"2026-02-15"}
                                """))
                .andExpect(status().isCreated());
        mvc.perform(put(PATH + "/OTHERS/12").principal(MEMBER).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":25,"expenseDate":"2026-02-15"}
                                """))
                .andExpect(status().isNoContent());

        verify(expenses).createInventory(EMAIL, new CreateInventoryExpenseRequest(12L, new BigDecimal("2.50"), DATE));
        verify(expenses).createMaintenance(EMAIL, new CreateMaintenanceExpenseRequest(12L, BigDecimal.valueOf(25), "Repair"));
        verify(otherExpenses).create(EMAIL, new CreateOtherExpenseRequest("Utilities", "Power", BigDecimal.valueOf(25), DATE));
        verify(expenses).update(EMAIL, 12L, ExpenseCategory.OTHERS,
                new UpdateExpenseRequest(DATE, null, BigDecimal.valueOf(25), null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-2"})
    void rejectsNonPositiveAmountsBeforeCallingServices(String amount) throws Exception {
        mvc.perform(post(PATH + "/maintenance").principal(MEMBER).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"equipmentId":12,"amount":%s,"description":"Repair"}
                                """.formatted(amount)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("amount")));
        mvc.perform(post(PATH + "/others").principal(MEMBER).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Utilities","description":"Power","amount":%s,"expenseDate":"2026-02-15"}
                                """.formatted(amount)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("amount")));
        verifyNoInteractions(expenses, otherExpenses);
    }

    @Test
    void rejectsInvalidCategoryAndMalformedRequestBodies() throws Exception {
        mvc.perform(get(PATH).principal(MEMBER).param("category", "UNKNOWN"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("Category")));
        mvc.perform(post(PATH + "/inventory").principal(MEMBER).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Provide valid JSON with the required expense fields, numeric amounts and dates in YYYY-MM-DD format."));
        mvc.perform(post(PATH + "/others").principal(MEMBER).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Provide valid JSON with name, description, numeric amount and expenseDate in YYYY-MM-DD format."));
        verifyNoInteractions(expenses, otherExpenses);
    }

    @Test
    void preservesTheServiceErrorStatusAndMessage() throws Exception {
        when(expenses.list(EMAIL, ExpenseCategory.INVENTORY, "2026-00"))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid inventory expense month."));
        when(otherExpenses.list(EMAIL, "2026-00"))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid other expense month."));

        mvc.perform(get(PATH).principal(MEMBER).param("category", "INVENTORY").param("month", "2026-00"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Invalid inventory expense month."));
        mvc.perform(get(PATH + "/others").principal(MEMBER).param("month", "2026-00"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Invalid other expense month."));
    }
}
