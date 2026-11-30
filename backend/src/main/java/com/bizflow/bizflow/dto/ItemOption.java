package com.bizflow.bizflow.dto;

/** An inventory item as a picker option. SKU is the pack size and tells apart items with the same name. */
public record ItemOption(Long itemId, String name, String sku, String unit) {
}
