package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.Equipment;

import java.math.BigDecimal;
import java.time.Instant;

public record EquipmentResponse(Long id, String name, String company, BigDecimal cost,
                                Instant createdAt, String createdBy) {
    public static EquipmentResponse from(Equipment equipment) {
        return new EquipmentResponse(equipment.getId(), equipment.getName(), equipment.getCompany(),
                equipment.getCost(), equipment.getCreatedAt().toInstant(), equipment.getCreatedBy());
    }
}
