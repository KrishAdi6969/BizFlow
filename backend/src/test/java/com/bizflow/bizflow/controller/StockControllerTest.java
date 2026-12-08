package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AdjustStockRequest;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.dto.StockTransactionResponse;
import com.bizflow.bizflow.enums.AdjustmentReason;
import com.bizflow.bizflow.enums.RemovalReason;
import com.bizflow.bizflow.enums.StockTransactionType;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.inventory.StockService;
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
    private static final String REMOVE_URL = "/api/inventory/items/42/remove";
    private static final String ADJUST_URL = "/api/inventory/items/42/adjust";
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
                Arguments.of("quantity", body("1.5", "null", today, "2.50")),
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

    @Test
    void removesStockAndReturnsTheRecordedTransactionWith201() throws Exception {
        when(service.remove(eq(EMAIL), eq(42L), any())).thenReturn(removal());

        mvc.perform(post(REMOVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity":4,"reason":"USED","note":"Morning bake"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("REMOVE"))
                .andExpect(jsonPath("$.quantityChange").value(-4))
                .andExpect(jsonPath("$.reason").value("USED"))
                .andExpect(jsonPath("$.note").value("Morning bake"));
        verify(service).remove(EMAIL, 42L, new RemoveStockRequest(new BigDecimal("4"), RemovalReason.USED, "Morning bake"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRemovals")
    void rejectsInvalidRemovalsWithoutRecordingAnything(String field, String body) throws Exception {
        mvc.perform(post(REMOVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(service);
    }

    static Stream<Arguments> invalidRemovals() {
        return Stream.of(
                Arguments.of("quantity", "{\"quantity\":null,\"reason\":\"USED\"}"),
                Arguments.of("quantity", "{\"quantity\":0,\"reason\":\"USED\"}"),
                Arguments.of("quantity", "{\"quantity\":-2,\"reason\":\"USED\"}"),
                Arguments.of("quantity", "{\"quantity\":1.5,\"reason\":\"USED\"}"),
                Arguments.of("reason", "{\"quantity\":1}"),
                Arguments.of("note", "{\"quantity\":1,\"reason\":\"USED\",\"note\":\"" + "x".repeat(256) + "\"}"));
    }

    @Test
    void rejectsAnUnknownRemovalReason() throws Exception {
        mvc.perform(post(REMOVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1,\"reason\":\"STOLEN\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void removingMoreThanAvailableReturns400WithTheReason() throws Exception {
        when(service.remove(eq(EMAIL), eq(42L), any())).thenThrow(new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Quantity removed exceeds available (3)."));

        mvc.perform(post(REMOVE_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":5,\"reason\":\"SOLD\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Quantity removed exceeds available (3)."));
    }

    @Test
    void adjustsStockAndReturnsTheRecordedTransactionWith201() throws Exception {
        when(service.adjust(eq(EMAIL), eq(42L), any())).thenReturn(adjustment());

        mvc.perform(post(ADJUST_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"countedQuantity":11,"reason":"COUNT_CORRECTION","note":"Shelf recount"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ADJUST"))
                .andExpect(jsonPath("$.quantityBefore").value(12))
                .andExpect(jsonPath("$.quantityAfter").value(11))
                .andExpect(jsonPath("$.reason").value("COUNT_CORRECTION"));
        verify(service).adjust(EMAIL, 42L,
                new AdjustStockRequest(new BigDecimal("11"), AdjustmentReason.COUNT_CORRECTION, "Shelf recount"));
    }

    @Test
    void countedQuantityOfZeroIsAccepted() throws Exception {
        when(service.adjust(eq(EMAIL), eq(42L), any())).thenReturn(adjustment());

        mvc.perform(post(ADJUST_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countedQuantity\":0,\"reason\":\"EXPIRED\"}"))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidAdjustments")
    void rejectsInvalidAdjustmentsWithoutRecordingAnything(String field, String body) throws Exception {
        mvc.perform(post(ADJUST_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(service);
    }

    static Stream<Arguments> invalidAdjustments() {
        return Stream.of(
                Arguments.of("countedQuantity", "{\"reason\":\"COUNT_CORRECTION\"}"),
                Arguments.of("countedQuantity", "{\"countedQuantity\":-1,\"reason\":\"COUNT_CORRECTION\"}"),
                Arguments.of("countedQuantity", "{\"countedQuantity\":1.5,\"reason\":\"COUNT_CORRECTION\"}"),
                Arguments.of("countedQuantity", "{\"countedQuantity\":1000000000,\"reason\":\"COUNT_CORRECTION\"}"),
                Arguments.of("reason", "{\"countedQuantity\":1}"),
                Arguments.of("note", "{\"countedQuantity\":1,\"reason\":\"OTHER\",\"note\":\"" + "x".repeat(256) + "\"}"));
    }

    @Test
    void rejectsAnUnknownAdjustmentReason() throws Exception {
        mvc.perform(post(ADJUST_URL).principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countedQuantity\":1,\"reason\":\"USED\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    private static String body(String quantity, String supplier, String date, String unitCost) {
        return """
                {"quantity":%s,"supplier":%s,"transactionDate":%s,"unitCost":%s}
                """.formatted(quantity, supplier, date, unitCost);
    }

    private StockTransactionResponse response() {
        return new StockTransactionResponse(100L, 42L, "Flour", "kg", StockTransactionType.RECEIVE,
                new BigDecimal("20"), new BigDecimal("3"), new BigDecimal("23"), "Supplier A",
                new BigDecimal("2.50"), null, null, LocalDate.of(2026, 10, 6), 3L, Instant.parse("2026-10-06T14:00:00Z"));
    }

    private StockTransactionResponse removal() {
        return new StockTransactionResponse(101L, 42L, "Flour", "kg", StockTransactionType.REMOVE,
                new BigDecimal("-4"), new BigDecimal("23"), new BigDecimal("19"), null, null,
                "USED", "Morning bake", LocalDate.of(2026, 10, 7), 3L, Instant.parse("2026-10-07T09:00:00Z"));
    }

    private StockTransactionResponse adjustment() {
        return new StockTransactionResponse(102L, 42L, "Olive oil", "L", StockTransactionType.ADJUST,
                new BigDecimal("-1"), new BigDecimal("12"), new BigDecimal("11"), null, null,
                "COUNT_CORRECTION", "Shelf recount", LocalDate.of(2026, 10, 8), 3L, Instant.parse("2026-10-08T09:00:00Z"));
    }
}
