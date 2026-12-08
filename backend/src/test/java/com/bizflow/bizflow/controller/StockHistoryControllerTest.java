package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.StockHistoryFilter;
import com.bizflow.bizflow.dto.StockHistoryEntry;
import com.bizflow.bizflow.enums.StockTransactionType;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.inventory.StockService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StockHistoryControllerTest {
    private static final String EMAIL = "manager@example.com";
    private StockService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(StockService.class);
        mvc = MockMvcBuilders.standaloneSetup(new StockHistoryController(service))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    @Test
    void returnsTransactionsWithItemSkuQuantityTypeDateAndUser() throws Exception {
        when(service.history(EMAIL, new StockHistoryFilter(null, null, 0, 50))).thenReturn(List.of(new StockHistoryEntry(
                5L, 42L, "Flour", "1", "kg", StockTransactionType.REMOVE, new BigDecimal("-4"), new BigDecimal("23"),
                new BigDecimal("19"), null, null, "USED", "Morning bake", LocalDate.of(2026, 10, 5),
                Timestamp.from(Instant.parse("2026-10-05T09:30:00Z")), "Jane", "Doe", "jane@example.com")));

        mvc.perform(get("/api/inventory/transactions").principal(() -> EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].itemId").value(42))
                .andExpect(jsonPath("$[0].itemName").value("Flour"))
                .andExpect(jsonPath("$[0].sku").value("1"))
                .andExpect(jsonPath("$[0].unit").value("kg"))
                .andExpect(jsonPath("$[0].type").value("REMOVE"))
                .andExpect(jsonPath("$[0].quantityChange").value(-4))
                .andExpect(jsonPath("$[0].reason").value("USED"))
                .andExpect(jsonPath("$[0].transactionDate").value("2026-10-05"))
                .andExpect(jsonPath("$[0].recordedBy").value("Jane Doe"))
                .andExpect(jsonPath("$[0].createdAt").exists());
    }

    @Test
    void passesItemTypeAndPagingThrough() throws Exception {
        when(service.history(EMAIL, new StockHistoryFilter(42L, StockTransactionType.RECEIVE, 2, 10))).thenReturn(List.of());

        mvc.perform(get("/api/inventory/transactions").principal(() -> EMAIL)
                        .param("itemId", "42").param("type", "RECEIVE").param("page", "2").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
        verify(service).history(EMAIL, new StockHistoryFilter(42L, StockTransactionType.RECEIVE, 2, 10));
    }

    @Test
    void rejectsAnUnknownTransactionType() throws Exception {
        mvc.perform(get("/api/inventory/transactions").principal(() -> EMAIL).param("type", "TRANSFER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for 'type'"));
        verifyNoInteractions(service);
    }

    @Test
    void unknownItemReturns404() throws Exception {
        when(service.history(eq(EMAIL), argThat(filter -> Long.valueOf(99L).equals(filter.itemId()))))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));

        mvc.perform(get("/api/inventory/transactions").principal(() -> EMAIL).param("itemId", "99"))
                .andExpect(status().isNotFound());
    }
}
