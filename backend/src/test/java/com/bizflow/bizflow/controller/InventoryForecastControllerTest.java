package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.InventoryForecast;
import com.bizflow.bizflow.dto.ItemForecast;
import com.bizflow.bizflow.enums.ForecastStatus;
import com.bizflow.bizflow.exception.handler.BizFlowExceptionHandler;
import com.bizflow.bizflow.service.analytics.InventoryForecastService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class InventoryForecastControllerTest {
    private static final String EMAIL = "manager@example.com";
    private static final String URL = "/api/v1/analysis/forecast";
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);

    private InventoryForecastService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(InventoryForecastService.class);
        mvc = MockMvcBuilders.standaloneSetup(new InventoryForecastController(service))
                .setControllerAdvice(new BizFlowExceptionHandler())
                .build();
    }

    private static InventoryForecast sample(int horizon) {
        return new InventoryForecast(TODAY, horizon, 90, 1, List.of(new ItemForecast(1L, "Flour", "1", "kg",
                new BigDecimal("10"), new BigDecimal("5"), new BigDecimal("3.40"), new BigDecimal("2.9"),
                TODAY.plusDays(2), ForecastStatus.RUNS_OUT_SOON, true, new BigDecimal("43"), 30, 6)));
    }

    @Test
    void returnsTheForecastWithTheDefaultWarningPeriod() throws Exception {
        when(service.forecast(EMAIL, 14)).thenReturn(sample(14));

        mvc.perform(get(URL).principal(() -> EMAIL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horizonDays").value(14))
                .andExpect(jsonPath("$.atRiskCount").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Flour"))
                .andExpect(jsonPath("$.items[0].depletionDate").value("2026-12-01"))
                .andExpect(jsonPath("$.items[0].status").value("RUNS_OUT_SOON"))
                .andExpect(jsonPath("$.items[0].suggestedReorder").value(43));
    }

    @Test
    void passesTheWarningPeriod() throws Exception {
        when(service.forecast(EMAIL, 30)).thenReturn(sample(30));

        mvc.perform(get(URL).principal(() -> EMAIL).param("horizonDays", "30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horizonDays").value(30));
    }

    @Test
    void rejectsAnInvalidWarningPeriod() throws Exception {
        when(service.forecast(EMAIL, 0)).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "bad"));

        mvc.perform(get(URL).principal(() -> EMAIL).param("horizonDays", "0"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(URL).principal(() -> EMAIL).param("horizonDays", "abc"))
                .andExpect(status().isBadRequest());
    }
}
