package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.CreateEquipmentRequest;
import com.bizflow.bizflow.dto.EquipmentResponse;
import com.bizflow.bizflow.entity.Equipment;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.EquipmentRepository;
import com.bizflow.bizflow.service.EquipmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EquipmentServiceImpl implements EquipmentService {
    private final EquipmentRepository equipmentRepository;
    private final AuthRepository authRepository;

    @Override
    public List<EquipmentResponse> list(String email) {
        Long businessId = requireBusinessId(email);
        return equipmentRepository.findByBusinessIdOrderByCreatedAtDescIdDesc(businessId)
                .stream().map(EquipmentResponse::from).toList();
    }

    @Override
    @Transactional
    public EquipmentResponse create(String email, CreateEquipmentRequest request) {
        Long businessId = requireBusinessId(email);
        Long userId = authRepository.findUserByEmailAndEnabled(email, true)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found."))
                .getId();
        Equipment equipment = new Equipment();
        equipment.setBusinessId(businessId);
        equipment.setName(request.name());
        equipment.setCompany(request.company());
        equipment.setCost(request.cost().setScale(2, RoundingMode.UNNECESSARY));
        equipment.setUserId(userId);
        return EquipmentResponse.from(equipmentRepository.saveAndFlush(equipment));
    }

    private Long requireBusinessId(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }
        Long businessId = authRepository.findBusinessIdByUserEmail(email);
        if (businessId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No business membership was found.");
        }
        return businessId;
    }
}
