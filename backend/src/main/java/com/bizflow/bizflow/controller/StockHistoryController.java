package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.StockHistoryEntry;
import com.bizflow.bizflow.enums.StockTransactionType;
import com.bizflow.bizflow.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

/** Inventory history for the signed-in user's business, newest first. Omit itemId for the whole business. */
@RestController
@RequestMapping("/api/inventory/transactions")
@RequiredArgsConstructor
public class StockHistoryController {
    private final StockService stockService;

    @GetMapping
    public List<StockHistoryEntry> history(Principal principal,
                                           @RequestParam(required = false) Long itemId,
                                           @RequestParam(required = false) StockTransactionType type,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "50") int size) {
        return stockService.history(principal == null ? null : principal.getName(), itemId, type, page, size);
    }
}
