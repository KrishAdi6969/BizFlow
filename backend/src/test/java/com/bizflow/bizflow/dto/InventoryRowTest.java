package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Inventory;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryRowTest {

    @Test
    void includesTheSkuSoTheListCanTellPackSizesOfTheSameItemApart() {
        InventoryRow row = InventoryRow.from(item("1", "10"));

        assertThat(row.name()).isEqualTo("Carrot");
        assertThat(row.sku()).isEqualTo("1");
        assertThat(row.unit()).isEqualTo("kg");
        assertThat(row.quantity()).isEqualByComparingTo("10");
    }

    @Test
    void skuIsOptional() {
        assertThat(InventoryRow.from(item(null, "7")).sku()).isNull();
    }

    private Inventory item(String sku, String quantity) {
        Inventory item = new Inventory();
        item.setId(1L);
        item.setName("Carrot");
        item.setSku(sku);
        item.setUnit("kg");
        item.setQuantity(new BigDecimal(quantity));
        item.setMinLevel(BigDecimal.ZERO);
        return item;
    }
}
