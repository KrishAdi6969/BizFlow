package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Equipment;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record EquipmentResponse(Long id, String name, String company, BigDecimal cost,
                                Instant createdAt, Long userId, LocalDate lastRepairDate) {
    public static EquipmentResponse from(Equipment equipment) {
        return new EquipmentResponse(equipment.getId(), equipment.getName(), equipment.getCompany(),
                equipment.getCost(), equipment.getCreatedAt().toInstant(), equipment.getUserId(),
                equipment.getLastRepairDate());
    }
}
