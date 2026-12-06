package com.bizflow.bizflow.equipment;

import com.bizflow.bizflow.dto.CreateEquipmentRequest;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class EquipmentPersistenceTest {
    @Autowired EquipmentService equipmentService;
    @Autowired AuthRepository authRepository;
    @Autowired BusinessRepository businessRepository;
    @Autowired StaffRepository staffRepository;
    @Autowired JdbcTemplate jdbc;

    @Test
    void persistsCreatorIdInRenamedTableAndListsOnlyOwnBusiness() {
        User owner = createMember();
        User otherOwner = createMember();
        var saved = equipmentService.create(owner.getEmail(),
                new CreateEquipmentRequest("Oven", "Samsung", new BigDecimal("1200.50")));
        equipmentService.create(otherOwner.getEmail(),
                new CreateEquipmentRequest("Fridge", "LG", new BigDecimal("2000.00")));

        assertThat(saved.userId()).isEqualTo(owner.getId());
        assertThat(saved.createdAt()).isNotNull();
        assertThat(jdbc.queryForObject("SELECT user_id FROM equipments WHERE id = ?", Long.class, saved.id()))
                .isEqualTo(owner.getId());
        assertThat(equipmentService.list(owner.getEmail())).extracting("id").containsExactly(saved.id());
    }

    private User createMember() {
        User user = new User();
        user.setEmail("equipment-" + UUID.randomUUID() + "@example.com");
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        user = authRepository.saveAndFlush(user);
        Business business = businessRepository.saveAndFlush(Business.builder().name("Equipment integration test").build());
        Staff staff = Staff.builder().firstName("Test").lastName("User").userId(user.getId()).build();
        staff.setBusinessId(business.getId());
        staffRepository.saveAndFlush(staff);
        return user;
    }
}
