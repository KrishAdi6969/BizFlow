package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.CreateEquipmentRequest;
import com.bizflow.bizflow.entity.Equipment;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.EquipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EquipmentServiceImplTest {
    private static final String EMAIL = "owner@example.com";
    private static final Instant CREATED_AT = Instant.parse("2026-10-20T12:00:00Z");
    @Mock EquipmentRepository equipmentRepository;
    @Mock AuthRepository authRepository;
    private EquipmentServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new EquipmentServiceImpl(equipmentRepository, authRepository);
    }

    @Test
    void createsEquipmentWithAuthenticatedBusinessUserIdAndExactCost() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(7L);
        User user = new User();
        user.setId(3L);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user));
        when(equipmentRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            Equipment equipment = invocation.getArgument(0);
            assertThat(equipment.getBusinessId()).isEqualTo(7L);
            assertThat(equipment.getUserId()).isEqualTo(3L);
            assertThat(equipment.getName()).isEqualTo("Oven");
            assertThat(equipment.getCompany()).isEqualTo("Samsung");
            assertThat(equipment.getCost()).isEqualTo(new BigDecimal("1200.50"));
            equipment.setId(10L);
            equipment.setCreatedAt(Timestamp.from(CREATED_AT));
            return equipment;
        });
        var response = service.create(EMAIL,
                new CreateEquipmentRequest(" Oven ", " Samsung ", new BigDecimal("1200.5")));
        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.createdAt()).isEqualTo(CREATED_AT);
        assertThat(response.userId()).isEqualTo(3L);
        assertThat(response.cost()).isEqualTo(new BigDecimal("1200.50"));
    }

    @Test
    void listsOnlyEquipmentForAuthenticatedBusiness() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(7L);
        Equipment equipment = new Equipment();
        equipment.setId(10L);
        equipment.setBusinessId(7L);
        equipment.setName("Oven");
        equipment.setCompany("Samsung");
        equipment.setCost(new BigDecimal("1200.50"));
        equipment.setUserId(3L);
        equipment.setCreatedAt(Timestamp.from(CREATED_AT));
        when(equipmentRepository.findByBusinessIdOrderByCreatedAtDescIdDesc(7L)).thenReturn(List.of(equipment));

        var response = service.list(EMAIL);

        assertThat(response).hasSize(1);
        assertThat(response.getFirst().name()).isEqualTo("Oven");
        verify(equipmentRepository).findByBusinessIdOrderByCreatedAtDescIdDesc(7L);
        verifyNoMoreInteractions(equipmentRepository);
    }

    @Test
    void returnsEmptyListWhenBusinessHasNoEquipment() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(7L);
        when(equipmentRepository.findByBusinessIdOrderByCreatedAtDescIdDesc(7L)).thenReturn(List.of());
        assertThat(service.list(EMAIL)).isEmpty();
    }

    @Test
    void refusesBothOperationsWithoutBusinessMembership() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(null);
        assertThatThrownBy(() -> service.list(EMAIL)).isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode().value()).isEqualTo(403));
        assertThatThrownBy(() -> service.create(EMAIL,
                new CreateEquipmentRequest("Oven", "Samsung", BigDecimal.ONE)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode().value()).isEqualTo(403));
        verifyNoInteractions(equipmentRepository);
    }

    @Test
    void refusesBothOperationsWithoutAnAuthenticatedEmail() {
        assertThatThrownBy(() -> service.list(null)).isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode().value()).isEqualTo(401));
        assertThatThrownBy(() -> service.create(" ", null)).isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode().value()).isEqualTo(401));
        verifyNoInteractions(authRepository, equipmentRepository);
    }

    @Test
    void refusesCreationWhenAuthenticatedUserIsNoLongerActive() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(7L);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create(EMAIL,
                new CreateEquipmentRequest("Oven", "Samsung", BigDecimal.ONE)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode().value()).isEqualTo(401));
        verifyNoInteractions(equipmentRepository);
    }
}
