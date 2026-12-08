package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.*;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.response.ErrorResponse;
import com.bizflow.bizflow.service.expense.ExpenseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.security.Principal;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/expenses")
@RequiredArgsConstructor
public class ExpenseController {
    private final ExpenseService expenseService;

    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorResponse> handleInvalidCategory() {
        String message = "Category is required and must be INVENTORY, MAINTENANCE or OTHERS.";
        return ResponseEntity.badRequest().body(new ErrorResponse(HttpStatus.BAD_REQUEST.value(), message, Instant.now()));
    }

    @PutMapping("/{category}/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(Principal principal, @PathVariable ExpenseCategory category, @PathVariable Long id,
                       @Valid @RequestBody UpdateExpenseRequest request) {
        expenseService.update(principal == null ? null : principal.getName(), id, category, request);
    }

    @GetMapping("/options/equipment")
    public List<EquipmentExpenseOption> equipmentOptions(Principal principal) {
        return expenseService.equipmentOptions(principal == null ? null : principal.getName());
    }

    @PostMapping("/maintenance")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse createMaintenance(Principal principal, @Valid @RequestBody CreateMaintenanceExpenseRequest request) {
        return expenseService.createMaintenance(principal == null ? null : principal.getName(), request);
    }

    @GetMapping
    public List<ExpenseResponse> list(Principal principal, @RequestParam ExpenseCategory category,
                                      @RequestParam(required = false) String month) {
        return expenseService.list(principal == null ? null : principal.getName(), category, month);
    }

    @GetMapping("/months")
    public List<String> months(Principal principal) {
        return expenseService.months(principal == null ? null : principal.getName());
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
