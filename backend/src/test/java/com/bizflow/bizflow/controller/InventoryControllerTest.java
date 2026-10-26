package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.InventoryItemRequest;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.service.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class InventoryControllerTest {
    private static final String EMAIL = "manager@example.com";
    private InventoryService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(InventoryService.class);
        mvc = MockMvcBuilders.standaloneSetup(new InventoryController(
                        mock(InventoryRepository.class), mock(InventoryCategoryRepository.class), service))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    @Test
    void acceptsANumericSkuAndWholeQuantities() throws Exception {
        mvc.perform(post("/api/inventory/items").param("businessId", "7").principal(() -> EMAIL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("1.5", "10", "2")))
                .andExpect(status().isCreated());
        verify(service).create(7L, EMAIL, new InventoryItemRequest("Rice", new BigDecimal("1.5"), 3L, "kg",
                new BigDecimal("10"), new BigDecimal("2"), null));
    }

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource({
            "sku,      null",
            "sku,      0",
            "sku,      -1",
            "sku,      1.0001",
            "sku,      1000000000",
            "quantity, 10.5",
            "quantity, -1",
            "minLevel, 2.5",
            "minLevel, -1",
    })
    void rejectsInvalidSkuAndQuantitiesOnCreate(String field, String value) throws Exception {
        String sku = field.equals("sku") ? value : "1";
        String quantity = field.equals("quantity") ? value : "10";
        String minLevel = field.equals("minLevel") ? value : "2";

        mvc.perform(post("/api/inventory/items").param("businessId", "7").contentType(MediaType.APPLICATION_JSON)
                        .content(body(sku, quantity, minLevel)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsATextSku() throws Exception {
        mvc.perform(post("/api/inventory/items").param("businessId", "7").contentType(MediaType.APPLICATION_JSON)
                        .content(body("\"FL-001\"", "10", "2")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void skuIsAlsoRequiredWhenEditing() throws Exception {
        mvc.perform(put("/api/inventory/items/5").param("businessId", "7").contentType(MediaType.APPLICATION_JSON)
                        .content(body("null", "null", "2")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sku").exists());
        verifyNoInteractions(service);
    }

    private static String body(String sku, String quantity, String minLevel) {
        return """
                {"name":"Rice","sku":%s,"categoryId":3,"unit":"kg","quantity":%s,"minLevel":%s}
                """.formatted(sku, quantity, minLevel);
    }
}
