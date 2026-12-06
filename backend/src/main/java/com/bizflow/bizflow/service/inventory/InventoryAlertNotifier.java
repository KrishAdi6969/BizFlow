package com.bizflow.bizflow.service.inventory;

import com.bizflow.bizflow.dto.AlertDraft;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Evaluates inventory stock levels and emits alerts only when an item crosses
 * into a low-stock or out-of-stock state, preventing duplicate alert spam.
 */
@Component
@RequiredArgsConstructor
public class InventoryAlertNotifier {

    private static final String REFERENCE_TYPE = "INVENTORY_ITEM";

    private final AlertService alertService;

    /**
     * Checks a stock change (removal or adjustment) and emits an alert only when
     * crossing a threshold (into 0 or from above minLevel to at/below minLevel).
     */
    public void notifyOnStockChange(Inventory item, BigDecimal previousQuantity) {
        BigDecimal current = safe(item.getQuantity());
        BigDecimal before = safe(previousQuantity);
        BigDecimal minLevel = safe(item.getMinLevel());

        // Emit CRITICAL only on the transition to 0 so already-empty items don't re-alert.
        if (current.compareTo(BigDecimal.ZERO) == 0 && before.compareTo(BigDecimal.ZERO) > 0) {
            emitOutOfStock(item);
            return;
        }

        // Emit WARNING only when crossing from above minLevel down to at/below minLevel.
        if (isLowStock(current, minLevel) && before.compareTo(minLevel) > 0) {
            emitLowStock(item, current, minLevel);
        }
    }

    /** Checks a newly created item and alerts immediately if it starts out low or empty. */
    public void notifyOnItemCreated(Inventory item) {
        BigDecimal current = safe(item.getQuantity());
        BigDecimal minLevel = safe(item.getMinLevel());
        if (!hasMinLevel(minLevel) || current.compareTo(minLevel) > 0) {
            return;
        }
        if (current.compareTo(BigDecimal.ZERO) == 0) {
            emitOutOfStock(item);
        } else {
            emitLowStock(item, current, minLevel);
        }
    }

    /** Alerts if raising an item's minimum level pushes its existing stock into a low state. */
    public void notifyOnMinLevelChanged(Inventory item, BigDecimal previousMinLevel) {
        BigDecimal current = safe(item.getQuantity());
        BigDecimal newMin = safe(item.getMinLevel());
        BigDecimal oldMin = safe(previousMinLevel);

        boolean wasAlreadyLow = isLowStock(current, oldMin);
        boolean isNowLow = isLowStock(current, newMin);
        if (!wasAlreadyLow && isNowLow) {
            if (current.compareTo(BigDecimal.ZERO) == 0) {
                emitOutOfStock(item);
            } else {
                emitLowStock(item, current, newMin);
            }
        }
    }

    private void emitLowStock(Inventory item, BigDecimal current, BigDecimal minLevel) {
        String message = item.getName() + " is down to " + formatNumber(current)
                + " (minimum: " + formatNumber(minLevel) + ").";
        emitStockAlert(item, AlertSeverity.WARNING, "Low stock: " + item.getName(), message);
    }

    private void emitOutOfStock(Inventory item) {
        String name = item.getName();
        emitStockAlert(item, AlertSeverity.CRITICAL, "Out of stock: " + name,
                name + " is now out of stock (0 remaining).");
    }

    private void emitStockAlert(Inventory item, AlertSeverity severity, String title, String message) {
        Long businessId = item.getBusinessId();
        Long referenceId = item.getId();
        var alert = new AlertDraft(businessId, AlertCategory.INVENTORY, severity, title, message,
                REFERENCE_TYPE, referenceId);
        alertService.createAlert(alert);
    }

    private boolean isLowStock(BigDecimal quantity, BigDecimal minLevel) {
        return hasMinLevel(minLevel) && quantity.compareTo(minLevel) <= 0;
    }

    private boolean hasMinLevel(BigDecimal minLevel) {
        return minLevel.compareTo(BigDecimal.ZERO) > 0;
    }

    private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String formatNumber(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
