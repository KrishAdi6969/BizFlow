package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.CreateEquipmentRequest;
import com.bizflow.bizflow.dto.EquipmentResponse;

import java.util.List;

public interface EquipmentService {
    List<EquipmentResponse> list(String email);
    EquipmentResponse create(String email, CreateEquipmentRequest request);
}
