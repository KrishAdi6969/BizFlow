package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.StockTransactionResponse;
import com.bizflow.bizflow.enums.StockTransactionType;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.StockService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StockControllerTest {
    private static final String EMAIL = "manager@example.com";
    private static final String RECEIVE_URL = "/api/inventory/items/42/receive";
    private StockService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(StockService.class);
        mvc = MockMvcBuilders.standaloneSetup(new StockController(service))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    @Test
    void receivesStockAndReturnsTheRecordedTransactionWith201() throws Exception {
        when(service.receive(eq(EMAIL), eq(42L), any())).thenReturn(response());

        mvc.perform(post(RECEIVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content(body("20", "\"Supplier A\"", "\"2026-10-06\"", "2.50")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.type").value("RECEIVE"))
                .andExpect(jsonPath("$.quantityChange").value(20))
                .andExpect(jsonPath("$.quantityAfter").value(23))
                .andExpect(jsonPath("$.transactionDate").value("2026-10-06"))
                .andExpect(jsonPath("$.userId").value(3));
        verify(service).receive(EMAIL, 42L, new ReceiveStockRequest(
                new BigDecimal("20"), "Supplier A", LocalDate.of(2026, 10, 6), new BigDecimal("2.50")));
    }

    @Test
    void supplierIsOptional() throws Exception {
        when(service.receive(eq(EMAIL), eq(42L), any())).thenReturn(response());

        mvc.perform(post(RECEIVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content(body("20", "null", "\"2026-10-06\"", "2.50")))
                .andExpect(status().isCreated());
    }

    @Test
    void todayIsAnAcceptedDate() throws Exception {
        when(service.receive(eq(EMAIL), eq(42L), any())).thenReturn(response());

        mvc.perform(post(RECEIVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content(body("20", "null", "\"" + LocalDate.now() + "\"", "2.50")))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidReceipts")
    void rejectsInvalidReceiptsWithoutRecordingAnything(String field, String body) throws Exception {
        mvc.perform(post(RECEIVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(service);
    }

    static Stream<Arguments> invalidReceipts() {
        String today = "\"" + LocalDate.now() + "\"";
        String tomorrow = "\"" + LocalDate.now().plusDays(1) + "\"";
        return Stream.of(
                Arguments.of("quantity", body("null", "null", today, "2.50")),
                Arguments.of("quantity", body("0", "null", today, "2.50")),
                Arguments.of("quantity", body("-1", "null", today, "2.50")),
                Arguments.of("quantity", body("1.0001", "null", today, "2.50")),
                Arguments.of("quantity", body("1000000000", "null", today, "2.50")),
                Arguments.of("transactionDate", body("20", "null", "null", "2.50")),
                Arguments.of("transactionDate", body("20", "null", tomorrow, "2.50")),
                Arguments.of("unitCost", body("20", "null", today, "null")),
                Arguments.of("unitCost", body("20", "null", today, "-0.01")),
                Arguments.of("unitCost", body("20", "null", today, "2.505")),
                Arguments.of("supplier",
                        body("20", "\"" + "x".repeat(101) + "\"", today, "2.50")));
    }

    @Test
    void rejectsMalformedBodies() throws Exception {
        for (String body : new String[]{"", "{", body("\"abc\"", "null", "\"2026-10-06\"", "2.50"),
                body("20", "null", "\"06/10/2026\"", "2.50")}) {
            mvc.perform(post(RECEIVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void unknownItemReturns404() throws Exception {
        when(service.receive(eq(EMAIL), eq(42L), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));

        mvc.perform(post(RECEIVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content(body("20", "null", "\"2026-10-06\"", "2.50")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Item not found"));
    }

    private static String body(String quantity, String supplier, String date, String unitCost) {
        return """
                {"quantity":%s,"supplier":%s,"transactionDate":%s,"unitCost":%s}
                """.formatted(quantity, supplier, date, unitCost);
    }

    private StockTransactionResponse response() {
        return new StockTransactionResponse(100L, 42L, "Flour", "kg", StockTransactionType.RECEIVE,
                new BigDecimal("20"), new BigDecimal("3"), new BigDecimal("23"), "Supplier A",
                new BigDecimal("2.50"), LocalDate.of(2026, 10, 6), 3L, Instant.parse("2026-10-06T14:00:00Z"));
    }
}
