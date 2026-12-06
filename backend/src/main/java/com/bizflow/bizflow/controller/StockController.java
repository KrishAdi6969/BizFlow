package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.AdjustStockRequest;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.dto.StockTransactionResponse;
import com.bizflow.bizflow.service.inventory.StockService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/** Stock movements for an item. The business is taken from the signed-in user, not from the request. */
@RestController
@RequestMapping("/api/inventory/items/{itemId}")
@RequiredArgsConstructor
public class StockController {
    private final StockService stockService;

    @PostMapping("/receive")
    @ResponseStatus(HttpStatus.CREATED)
    public StockTransactionResponse receive(Principal principal, @PathVariable Long itemId,
                                            @Valid @RequestBody ReceiveStockRequest request) {
        return stockService.receive(principal == null ? null : principal.getName(), itemId, request);
    }

    @PostMapping("/remove")
    @ResponseStatus(HttpStatus.CREATED)
    public StockTransactionResponse remove(Principal principal, @PathVariable Long itemId,
                                           @Valid @RequestBody RemoveStockRequest request) {
        return stockService.remove(principal == null ? null : principal.getName(), itemId, request);
    }

    @PostMapping("/adjust")
    @ResponseStatus(HttpStatus.CREATED)
    public StockTransactionResponse adjust(Principal principal, @PathVariable Long itemId,
                                           @Valid @RequestBody AdjustStockRequest request) {
        return stockService.adjust(principal == null ? null : principal.getName(), itemId, request);
    }
}
