package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.CategoryRequest;
import com.bizflow.bizflow.dto.InventoryItemRequest;
import com.bizflow.bizflow.dto.OptionResponse;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.inventory.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
        mvc = MockMvcBuilders.standaloneSetup(new InventoryController(service))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    @Test
    void passesItemFiltersToTheInventoryService() throws Exception {
        when(service.listItems(7L, "Rice", true, 3L)).thenReturn(List.of());

        mvc.perform(get("/api/inventory/items")
                        .param("businessId", "7").param("q", "Rice").param("lowOnly", "true").param("categoryId", "3"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).listItems(7L, "Rice", true, 3L);
    }

    @Test
    void listsCategoriesForTheRequestedBusiness() throws Exception {
        when(service.listCategories(7L)).thenReturn(List.of(new OptionResponse(3L, "Dry goods")));

        mvc.perform(get("/api/inventory/categories").param("businessId", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[0].name").value("Dry goods"));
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

    @Test
    void addsACategoryAndReturnsIt() throws Exception {
        when(service.createCategory(7L, new CategoryRequest("Dry goods"))).thenReturn(new OptionResponse(3L, "Dry goods"));

        mvc.perform(post("/api/inventory/categories").param("businessId", "7").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dry goods\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.name").value("Dry goods"));
    }

    @ParameterizedTest(name = "name = {0}")
    @CsvSource(value = {"''", "'   '", "null"}, nullValues = "null")
    void rejectsABlankCategoryName(String name) throws Exception {
        String json = name == null ? "{\"name\":null}" : "{\"name\":\"" + name + "\"}";
        mvc.perform(post("/api/inventory/categories").param("businessId", "7").contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Category name is required"));
        verifyNoInteractions(service);
    }

    @Test
    void rejectsACategoryNameLongerThan100Characters() throws Exception {
        mvc.perform(post("/api/inventory/categories").param("businessId", "7").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "a".repeat(101) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
        verifyNoInteractions(service);
    }

    @Test
    void aDuplicateCategoryNameIsAConflict() throws Exception {
        when(service.createCategory(7L, new CategoryRequest("Dry goods")))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "A category with this name already exists"));

        mvc.perform(post("/api/inventory/categories").param("businessId", "7").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Dry goods\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A category with this name already exists"));
    }

    private static String body(String sku, String quantity, String minLevel) {
        return """
                {"name":"Rice","sku":%s,"categoryId":3,"unit":"kg","quantity":%s,"minLevel":%s}
                """.formatted(sku, quantity, minLevel);
    }
}
