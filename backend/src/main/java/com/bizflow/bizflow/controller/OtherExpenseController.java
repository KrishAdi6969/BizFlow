package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.CreateOtherExpenseRequest;
import com.bizflow.bizflow.dto.OtherExpenseResponse;
import com.bizflow.bizflow.service.expense.OtherExpenseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/expenses")
@RequiredArgsConstructor
public class OtherExpenseController {
    private final OtherExpenseService otherExpenseService;

    @PostMapping("/others")
    @ResponseStatus(HttpStatus.CREATED)
    public OtherExpenseResponse create(Principal principal, @Valid @RequestBody CreateOtherExpenseRequest request) {
        return otherExpenseService.create(principal == null ? null : principal.getName(), request);
    }

    @GetMapping("/others")
    public List<OtherExpenseResponse> list(Principal principal, @RequestParam(required = false) String month) {
        return otherExpenseService.list(principal == null ? null : principal.getName(), month);
    }
}
