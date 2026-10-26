package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AdjustStockRequest;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.dto.StockTransactionResponse;

public interface StockService {
    StockTransactionResponse receive(String email, Long itemId, ReceiveStockRequest request);
    StockTransactionResponse remove(String email, Long itemId, RemoveStockRequest request);
    StockTransactionResponse adjust(String email, Long itemId, AdjustStockRequest request);
}
