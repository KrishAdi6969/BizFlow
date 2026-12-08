package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.enums.AlertCategory;

import java.time.Instant;
import java.time.LocalDate;

/** Optional query filters for listing business alerts without an unwieldy parameter list. */
public record AlertFilter(
        Instant since,
        LocalDate from,
        LocalDate to,
        AlertCategory category,
        Long inventoryCategoryId
) {
    /** Returns an empty filter that matches all alerts for the business. */
    public static AlertFilter none() {
        return new AlertFilter(null, null, null, null, null);
    }
}
