package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.CreateOtherExpenseRequest;
import com.bizflow.bizflow.dto.OtherExpenseResponse;

import java.util.List;

public interface OtherExpenseService {
    OtherExpenseResponse create(String email, CreateOtherExpenseRequest request);

    /** @param month optional {@code YYYY-MM}; when given, only that month's expenses are returned */
    List<OtherExpenseResponse> list(String email, String month);
}
