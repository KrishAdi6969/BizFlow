package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AdjustStockRequest;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.dto.StockHistoryEntry;
import com.bizflow.bizflow.dto.StockTransactionResponse;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.enums.StockTransactionType;

import java.util.List;

public interface StockService {
    StockTransactionResponse receive(String email, Long itemId, ReceiveStockRequest request);
    StockTransactionResponse remove(String email, Long itemId, RemoveStockRequest request);
    StockTransactionResponse adjust(String email, Long itemId, AdjustStockRequest request);
    void recordNewItem(String email, Inventory item);
    List<StockHistoryEntry> history(String email, Long itemId, StockTransactionType type, int page, int size);
}
