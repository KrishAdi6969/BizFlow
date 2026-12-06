package com.bizflow.bizflow.controller;

import com.bizflow.bizflow.dto.CreateEquipmentRequest;
import com.bizflow.bizflow.dto.EquipmentResponse;
import com.bizflow.bizflow.dto.UpdateRepairDateRequest;
import com.bizflow.bizflow.equipment.EquipmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/equipment")
@RequiredArgsConstructor
public class EquipmentController {
    private final EquipmentService equipmentService;

    @GetMapping
    public List<EquipmentResponse> list(Principal principal) {
        return equipmentService.list(principal == null ? null : principal.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EquipmentResponse create(Principal principal, @Valid @RequestBody CreateEquipmentRequest request) {
        return equipmentService.create(principal == null ? null : principal.getName(), request);
    }

    @PutMapping("/{id}/repair-date")
    public EquipmentResponse updateRepairDate(Principal principal, @PathVariable Long id,
                                              @Valid @RequestBody UpdateRepairDateRequest request) {
        return equipmentService.updateRepairDate(principal == null ? null : principal.getName(), id, request);
    }
}
