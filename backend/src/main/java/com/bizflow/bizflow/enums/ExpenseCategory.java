package com.bizflow.bizflow.enums;

public enum ExpenseCategory {
    INVENTORY, MAINTENANCE, OTHERS;

    /** Maintenance dates are recorded on the equipment and cannot be edited from an expense. */
    public boolean allowsExpenseDateEdit() {
        return this != MAINTENANCE;
    }
}
