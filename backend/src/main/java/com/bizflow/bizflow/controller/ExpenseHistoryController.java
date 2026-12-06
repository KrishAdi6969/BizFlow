package com.bizflow.bizflow.controller;


import com.bizflow.bizflow.dto.ExpenseHistoryResponse;
import com.bizflow.bizflow.service.expense.ExpenseHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("api/v1/expense/history")
public class ExpenseHistoryController {

    private final ExpenseHistoryService service;

    @GetMapping("/category")
    public ExpenseHistoryResponse getAllExpenseHistory(Principal principal, @RequestParam LocalDate startDate) {
        return service.getExpenseHistory(principal == null ? null : principal.getName(), startDate);
    }

}
