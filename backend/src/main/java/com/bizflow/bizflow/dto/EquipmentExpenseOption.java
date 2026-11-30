package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Equipment;

import java.time.LocalDate;

/** @param lastRepairDate latest repair date from the Analysis page, or null when none is recorded */
public record EquipmentExpenseOption(Long id, String name, LocalDate lastRepairDate) {
    public static EquipmentExpenseOption from(Equipment equipment) {
        return new EquipmentExpenseOption(equipment.getId(), equipment.getName(), equipment.getLastRepairDate());
    }
}
