package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.CreateInventoryExpenseRequest;
import com.bizflow.bizflow.dto.ExpenseResponse;
import com.bizflow.bizflow.dto.InventoryExpenseOption;
import com.bizflow.bizflow.entity.ExpenseCategory;
import java.util.List;

public interface ExpenseService {
    List<ExpenseResponse> list(String email, ExpenseCategory category, String month);
    List<InventoryExpenseOption> inventoryOptions(String email);
    ExpenseResponse createInventory(String email, CreateInventoryExpenseRequest request);
}
