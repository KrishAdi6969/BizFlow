package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.CreateEquipmentRequest;
import com.bizflow.bizflow.dto.EquipmentResponse;
import com.bizflow.bizflow.dto.UpdateRepairDateRequest;
import com.bizflow.bizflow.entity.Equipment;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.EquipmentRepository;
import com.bizflow.bizflow.service.EquipmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class EquipmentServiceImpl implements EquipmentService {
    private final EquipmentRepository equipmentRepository;
    private final AuthRepository authRepository;
    private final Clock clock;

    @Autowired
    public EquipmentServiceImpl(EquipmentRepository equipmentRepository, AuthRepository authRepository) {
        this(equipmentRepository, authRepository, Clock.systemDefaultZone());
    }

    /** Lets tests fix "today" when checking that a repair date is not in the future. */
    EquipmentServiceImpl(EquipmentRepository equipmentRepository, AuthRepository authRepository, Clock clock) {
        this.equipmentRepository = equipmentRepository;
        this.authRepository = authRepository;
        this.clock = clock;
    }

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

    @Override
    @Transactional
    public EquipmentResponse updateRepairDate(String email, Long id, UpdateRepairDateRequest request) {
        Equipment equipment = equipmentRepository.findByIdAndBusinessId(id, requireBusinessId(email))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Equipment was not found."));
        LocalDate repairDate = request.repairDate();
        if (repairDate.getYear() < 1900) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Repair date must be from year 1900 onward.");
        }
        if (repairDate.isAfter(LocalDate.now(clock))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Repair date cannot be in the future.");
        }
        equipment.setLastRepairDate(repairDate);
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
