package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.*;
import com.bizflow.bizflow.entity.ExpenseCategory;
import com.bizflow.bizflow.service.ExpenseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/expenses")
@RequiredArgsConstructor
public class ExpenseController {
    private final ExpenseService expenseService;

    @GetMapping
    public List<ExpenseResponse> list(Principal principal, @RequestParam ExpenseCategory category,
                                      @RequestParam(required = false) String month) {
        return expenseService.list(principal == null ? null : principal.getName(), category, month);
    }

    @GetMapping("/options/inventory")
    public List<InventoryExpenseOption> inventoryOptions(Principal principal) {
        return expenseService.inventoryOptions(principal == null ? null : principal.getName());
    }

    @PostMapping("/inventory")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse createInventory(Principal principal, @Valid @RequestBody CreateInventoryExpenseRequest request) {
        return expenseService.createInventory(principal == null ? null : principal.getName(), request);
    }
}
