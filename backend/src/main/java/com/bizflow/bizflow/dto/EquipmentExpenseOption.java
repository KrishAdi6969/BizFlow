package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Equipment;

public record EquipmentExpenseOption(Long id, String name) {
    public static EquipmentExpenseOption from(Equipment equipment) {
        return new EquipmentExpenseOption(equipment.getId(), equipment.getName());
    }
}
