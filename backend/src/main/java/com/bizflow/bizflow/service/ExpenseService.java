package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.CreateInventoryExpenseRequest;
import com.bizflow.bizflow.dto.ExpenseResponse;
import com.bizflow.bizflow.dto.InventoryExpenseOption;
import com.bizflow.bizflow.dto.EquipmentExpenseOption;
import com.bizflow.bizflow.dto.CreateMaintenanceExpenseRequest;
import com.bizflow.bizflow.enums.ExpenseCategory;
import com.bizflow.bizflow.dto.UpdateExpenseRequest;
import java.util.List;

public interface ExpenseService {
    void update(String email, Long id, ExpenseCategory category, UpdateExpenseRequest request);
    List<EquipmentExpenseOption> equipmentOptions(String email);
    ExpenseResponse createMaintenance(String email, CreateMaintenanceExpenseRequest request);
    List<ExpenseResponse> list(String email, ExpenseCategory category, String month);
    /** Months ({@code YYYY-MM}, newest first) in which the user's business has any expense. */
    List<String> months(String email);
    List<InventoryExpenseOption> inventoryOptions(String email);
    ExpenseResponse createInventory(String email, CreateInventoryExpenseRequest request);
}
