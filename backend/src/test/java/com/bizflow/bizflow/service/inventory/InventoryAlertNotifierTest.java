package com.bizflow.bizflow.service.inventory;

import com.bizflow.bizflow.dto.AlertDraft;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Unit tests for InventoryAlertNotifier covering threshold crossings and spam prevention. */
@ExtendWith(MockitoExtension.class)
class InventoryAlertNotifierTest {

    private static final long BUSINESS_ID = 7L;
    private static final long ITEM_ID = 42L;

    @Mock AlertService alertService;

    private InventoryAlertNotifier notifier;

    /** Creates a fresh notifier backed by a mocked AlertService before each test. */
    @BeforeEach
    void setUp() {
        notifier = new InventoryAlertNotifier(alertService);
    }

    /** Emits a WARNING alert when stock drops from above minLevel to at or below minLevel. */
    @Test
    void emitsLowStockWarningWhenCrossingBelowMinLevel() {
        Inventory flour = item("Flour", "3", "5");

        notifier.notifyOnStockChange(flour, new BigDecimal("8"));

        verify(alertService).createAlert(new AlertDraft(
                BUSINESS_ID,
                AlertCategory.INVENTORY,
                AlertSeverity.WARNING,
                "Low stock: Flour",
                "Flour is down to 3 (minimum: 5).",
                "INVENTORY_ITEM",
                ITEM_ID));
    }

    /** Emits a CRITICAL alert when stock drops from positive down to zero. */
    @Test
    void emitsCriticalOutOfStockAlertWhenReachingZero() {
        Inventory flour = item("Flour", "0", "5");

        notifier.notifyOnStockChange(flour, new BigDecimal("2"));

        verify(alertService).createAlert(new AlertDraft(
                BUSINESS_ID,
                AlertCategory.INVENTORY,
                AlertSeverity.CRITICAL,
                "Out of stock: Flour",
                "Flour is now out of stock (0 remaining).",
                "INVENTORY_ITEM",
                ITEM_ID));
    }

    /**
     * Avoids spamming duplicate alerts when an item was already below its minimum
     * and drops further without hitting zero.
     */
    @Test
    void doesNotRepeatLowStockAlertWhenAlreadyLow() {
        Inventory flour = item("Flour", "2", "5");

        notifier.notifyOnStockChange(flour, new BigDecimal("4"));

        verify(alertService, never()).createAlert(any());
    }

    /** Does not emit any alert when stock stays safely above minLevel or when minLevel is 0. */
    @Test
    void doesNotEmitAlertWhenAboveMinLevelOrMinLevelUnset() {
        notifier.notifyOnStockChange(item("Flour", "10", "5"), new BigDecimal("12"));
        notifier.notifyOnStockChange(item("Water", "2", "0"), new BigDecimal("5"));

        verify(alertService, never()).createAlert(any());
    }

    /** Emits a WARNING when a brand-new item is created already at or below its minimum level. */
    @Test
    void emitsLowStockAlertWhenNewItemStartsBelowMinLevel() {
        Inventory sugar = item("Sugar", "2", "5");

        notifier.notifyOnItemCreated(sugar);

        verify(alertService).createAlert(new AlertDraft(
                BUSINESS_ID,
                AlertCategory.INVENTORY,
                AlertSeverity.WARNING,
                "Low stock: Sugar",
                "Sugar is down to 2 (minimum: 5).",
                "INVENTORY_ITEM",
                ITEM_ID));
    }

    /** Emits a CRITICAL alert when a brand-new item has a positive minimum level but 0 stock. */
    @Test
    void emitsOutOfStockAlertWhenNewItemStartsAtZeroWithPositiveMinLevel() {
        Inventory sugar = item("Sugar", "0", "5");

        notifier.notifyOnItemCreated(sugar);

        verify(alertService).createAlert(new AlertDraft(
                BUSINESS_ID,
                AlertCategory.INVENTORY,
                AlertSeverity.CRITICAL,
                "Out of stock: Sugar",
                "Sugar is now out of stock (0 remaining).",
                "INVENTORY_ITEM",
                ITEM_ID));
    }

    /** Emits a WARNING when editing an item raises minLevel above its current stock. */
    @Test
    void emitsAlertWhenMinLevelIsRaisedAboveCurrentStock() {
        Inventory oil = item("Oil", "4", "10");

        notifier.notifyOnMinLevelChanged(oil, new BigDecimal("2"));

        verify(alertService).createAlert(new AlertDraft(
                BUSINESS_ID,
                AlertCategory.INVENTORY,
                AlertSeverity.WARNING,
                "Low stock: Oil",
                "Oil is down to 4 (minimum: 10).",
                "INVENTORY_ITEM",
                ITEM_ID));
    }

    /** Builds a minimal Inventory item for threshold testing. */
    private Inventory item(String name, String quantity, String minLevel) {
        Inventory item = new Inventory();
        item.setId(ITEM_ID);
        item.setBusinessId(BUSINESS_ID);
        item.setName(name);
        item.setQuantity(new BigDecimal(quantity));
        item.setMinLevel(new BigDecimal(minLevel));
        return item;
    }
}
