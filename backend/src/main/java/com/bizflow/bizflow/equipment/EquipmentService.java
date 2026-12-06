package com.bizflow.bizflow.equipment;

import com.bizflow.bizflow.dto.CreateEquipmentRequest;
import com.bizflow.bizflow.dto.EquipmentResponse;
import com.bizflow.bizflow.dto.UpdateRepairDateRequest;
import com.bizflow.bizflow.entity.Equipment;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.EquipmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service("equipmentServiceImpl")
@Transactional(readOnly = true)
public class EquipmentService {
    private static final int COST_SCALE = 2;
    private static final int EARLIEST_REPAIR_YEAR = 1900;

    private final EquipmentRepository equipmentRepository;
    private final AuthRepository authRepository;
    private final Clock clock;

    @Autowired
    public EquipmentService(EquipmentRepository equipmentRepository, AuthRepository authRepository) {
        this(equipmentRepository, authRepository, Clock.systemDefaultZone());
    }

    /** Lets tests fix "today" when checking that a repair date is not in the future. */
    EquipmentService(EquipmentRepository equipmentRepository, AuthRepository authRepository, Clock clock) {
        this.equipmentRepository = equipmentRepository;
        this.authRepository = authRepository;
        this.clock = clock;
    }

    public List<EquipmentResponse> list(String email) {
        Long businessId = requireBusinessId(email);
        var equipment = equipmentRepository.findByBusinessIdOrderByCreatedAtDescIdDesc(businessId);
        return equipment.stream().map(EquipmentResponse::from).toList();
    }

    @Transactional
    public EquipmentResponse create(String email, CreateEquipmentRequest request) {
        Long businessId = requireBusinessId(email);
        var active = authRepository.findUserByEmailAndEnabled(email, true);
        var user = active.orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found."));
        Long userId = user.getId();
        Equipment equipment = new Equipment();
        equipment.setBusinessId(businessId);
        equipment.setName(request.name());
        equipment.setCompany(request.company());
        equipment.setCost(request.cost().setScale(COST_SCALE, RoundingMode.UNNECESSARY));
        equipment.setUserId(userId);
        return EquipmentResponse.from(equipmentRepository.saveAndFlush(equipment));
    }

    @Transactional
    public EquipmentResponse updateRepairDate(String email, Long id, UpdateRepairDateRequest request) {
        Long businessId = requireBusinessId(email);
        var matchingEquipment = equipmentRepository.findByIdAndBusinessId(id, businessId);
        if (matchingEquipment.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Equipment was not found.");
        }
        Equipment equipment = matchingEquipment.get();
        LocalDate repairDate = request.repairDate();
        if (repairDate.getYear() < EARLIEST_REPAIR_YEAR) {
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
