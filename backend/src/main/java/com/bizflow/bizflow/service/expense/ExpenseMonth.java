package com.bizflow.bizflow.service.expense;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;

/** Parses the {@code YYYY-MM} month filter shared by the expense list endpoints. */
final class ExpenseMonth {
    private static final int YEAR_LENGTH = 4;
    private static final int EARLIEST_YEAR = 1900;

    private ExpenseMonth() {
    }

    /** @return the selected month, or {@code null} when no month filter was given */
    static YearMonth parse(String month) {
        if (month == null) {
            return null;
        }
        if (!month.matches("\\d{4}-(0[1-9]|1[0-2])") || Integer.parseInt(month.substring(0, YEAR_LENGTH)) < EARLIEST_YEAR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Month must use YYYY-MM format, from year 1900 onward.");
        }
        return YearMonth.parse(month);
    }
}
