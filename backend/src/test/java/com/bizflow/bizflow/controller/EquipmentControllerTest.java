package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.CreateEquipmentRequest;
import com.bizflow.bizflow.dto.EquipmentResponse;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.exception.handler.EquipmentExceptionHandler;
import com.bizflow.bizflow.service.EquipmentService;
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
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class EquipmentControllerTest {
    private static final String EMAIL = "owner@example.com";
    private EquipmentService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(EquipmentService.class);
        mvc = MockMvcBuilders.standaloneSetup(new EquipmentController(service))
                .setControllerAdvice(new EquipmentExceptionHandler(), new BizFlowExceptionHandler())
                .build();
    }

    @Test
    void returnsSavedEquipmentWith201() throws Exception {
        when(service.create(eq(EMAIL), any())).thenReturn(response());
        mvc.perform(post("/api/v1/equipment").principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" Oven ","company":" Samsung ","cost":1200.50}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.userId").value(3))
                .andExpect(jsonPath("$.createdBy").doesNotExist())
                .andExpect(jsonPath("$.cost").value(1200.50));
        verify(service).create(EMAIL, new CreateEquipmentRequest("Oven", "Samsung", new BigDecimal("1200.50")));
    }

    @Test
    void returnsExistingEquipmentOnGet() throws Exception {
        when(service.list(EMAIL)).thenReturn(List.of(response()));
        mvc.perform(get("/api/v1/equipment").principal(() -> EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Oven"))
                .andExpect(jsonPath("$[0].company").value("Samsung"));
    }

    @Test
    void returnsEmptyArray() throws Exception {
        when(service.list(EMAIL)).thenReturn(List.of());
        mvc.perform(get("/api/v1/equipment").principal(() -> EMAIL))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}", "null", "{", "{\"name\":\"Oven\",\"company\":\"Samsung\",\"cost\":\"abc\"}",
            "{\"name\":\" \",\"company\":\"Samsung\",\"cost\":10}",
            "{\"name\":\"Oven\",\"company\":\" \",\"cost\":10}",
            "{\"name\":\"Oven\",\"company\":\"Samsung\",\"cost\":0}",
            "{\"name\":\"Oven\",\"company\":\"Samsung\",\"cost\":-1}",
            "{\"name\":\"Oven\",\"company\":\"Samsung\",\"cost\":1.001}",
            "{\"name\":\"Oven\",\"company\":\"Samsung\",\"cost\":10000000000000}"
    })
    void rejectsInvalidRequestWithoutSaving(String body) throws Exception {
        mvc.perform(post("/api/v1/equipment").principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void rejectsNamesAndCompaniesBeyondDatabaseLimits() throws Exception {
        for (String body : List.of(
                "{\"name\":\"" + "x".repeat(51) + "\",\"company\":\"Samsung\",\"cost\":10}",
                "{\"name\":\"Oven\",\"company\":\"" + "x".repeat(256) + "\",\"cost\":10}")) {
            mvc.perform(post("/api/v1/equipment").principal(() -> EMAIL).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void preservesForbiddenStatusInsteadOfReturning500() throws Exception {
        when(service.list(EMAIL)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "No business membership was found."));
        mvc.perform(get("/api/v1/equipment").principal(() -> EMAIL))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value(403));
    }

    private EquipmentResponse response() {
        return new EquipmentResponse(10L, "Oven", "Samsung", new BigDecimal("1200.50"),
                Instant.parse("2026-10-20T12:00:00Z"), 3L);
    }
}
