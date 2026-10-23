package com.bizflow.bizflow.controller;


import com.bizflow.bizflow.dto.ExpenseHistoryResponse;
import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.service.ExpenseHistoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("api/v1/expense/history")
public class ExpenseHistoryController {

    @Autowired
    public ExpenseHistoryService service;

    @GetMapping("/category")
    public ExpenseHistoryResponse getAllExpenseHistory(Principal principal, @RequestParam LocalDate startDate){
        return service.getExpenseHistory(principal == null ? null : principal.getName(), startDate);
    }

}
