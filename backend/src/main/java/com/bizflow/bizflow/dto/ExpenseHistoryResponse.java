package com.bizflow.bizflow.dto;

import java.math.BigDecimal;
import java.util.Map;

public record ExpenseHistoryResponse(

        String month,
        Map<String, BigDecimal> category,
        BigDecimal amount
) {
}
