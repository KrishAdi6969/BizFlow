package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.StockTransactionType;

/** The optional stock-history filters and the page requested by the caller. */
public record StockHistoryFilter(Long itemId, StockTransactionType type, int page, int size) {
}
