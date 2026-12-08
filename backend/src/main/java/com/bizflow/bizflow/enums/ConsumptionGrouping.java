package com.bizflow.bizflow.enums;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** How the consumption series is bucketed. Weeks start on Monday. */
public enum ConsumptionGrouping {
    DAY, WEEK, MONTH;

    public LocalDate bucketEnd(LocalDate date) {
        return switch (this) {
            case DAY -> date;
            case WEEK -> date.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
            case MONTH -> date.with(TemporalAdjusters.lastDayOfMonth());
        };
    }
}
