package com.bizflow.bizflow.enums;

/** Why a purchase (stock receipt) was flagged as unusual. */
public enum AnomalyType {
    /** Far more units than this item is usually bought in. */
    HIGH_QUANTITY,
    /** The receipt cost far more than this item's purchases usually do. */
    HIGH_SPEND,
    /** The unit cost is well above what was usually paid for this item. */
    PRICE_INCREASE,
    /** Same item, date, supplier, quantity and unit cost as an earlier receipt: likely entered twice. */
    POSSIBLE_DUPLICATE
}
