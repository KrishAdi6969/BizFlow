package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.CreateEquipmentRequest;
import com.bizflow.bizflow.dto.EquipmentResponse;
import com.bizflow.bizflow.dto.UpdateRepairDateRequest;

import java.util.List;

public interface EquipmentService {
    List<EquipmentResponse> list(String email);
    EquipmentResponse create(String email, CreateEquipmentRequest request);
    /** Records the latest repair/maintenance date of one of the business's equipment. */
    EquipmentResponse updateRepairDate(String email, Long id, UpdateRepairDateRequest request);
}
