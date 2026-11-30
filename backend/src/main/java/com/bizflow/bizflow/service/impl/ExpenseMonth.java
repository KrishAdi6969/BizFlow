package com.bizflow.bizflow.service.impl;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;

/** Parses the {@code YYYY-MM} month filter shared by the expense list endpoints. */
final class ExpenseMonth {
    private ExpenseMonth() {
    }

    /** @return the selected month, or {@code null} when no month filter was given */
    static YearMonth parse(String month) {
        if (month == null) {
            return null;
        }
        if (!month.matches("\\d{4}-(0[1-9]|1[0-2])") || Integer.parseInt(month.substring(0, 4)) < 1900) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Month must use YYYY-MM format, from year 1900 onward.");
        }
        return YearMonth.parse(month);
    }
}
