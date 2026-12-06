package com.bizflow.bizflow.enums;

/** Where an item stands in the inventory forecast. */
public enum ForecastStatus {
    /** Nothing left on hand. */
    OUT_OF_STOCK,
    /** Expected to run out within the warning period. */
    RUNS_OUT_SOON,
    /** Expected to last beyond the warning period. */
    OK,
    /** Enough history, but none of it was used recently, so it is not expected to run out. */
    NOT_USED,
    /** Too little history to estimate a depletion date. */
    INSUFFICIENT_DATA;

    public boolean needsReorderWarning() {
        return this == OUT_OF_STOCK || this == RUNS_OUT_SOON;
    }
}
