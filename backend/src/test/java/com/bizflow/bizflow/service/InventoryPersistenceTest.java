package com.bizflow.bizflow.service;

import com.bizflow.bizflow.service.inventory.InventoryService;
import com.bizflow.bizflow.dto.InventoryExpenseOption;
import com.bizflow.bizflow.dto.InventoryItemRequest;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class InventoryPersistenceTest {
    @Autowired InventoryService inventoryService;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired BusinessRepository businessRepository;
    @Autowired InventoryCategoryRepository categoryRepository;
    @Autowired AuthRepository authRepository;

    private Long businessId;
    private Long categoryId;
    private String email;

    @BeforeEach
    void setUp() {
        businessId = businessRepository.saveAndFlush(Business.builder().name("Inventory integration test").build()).getId();
        InventoryCategory category = new InventoryCategory();
        category.setName("Grains " + UUID.randomUUID());
        category.setBusinessId(businessId);
        categoryId = categoryRepository.saveAndFlush(category).getId();

        // Adding an item records who added it in the item's history
        User user = new User();
        user.setEmail("inventory-" + UUID.randomUUID() + "@example.com");
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        email = authRepository.saveAndFlush(user).getEmail();
    }

    @Test
    void skusCanRepeatAcrossItemsAndPackSizesOfOneItem() {
        var rice1kg = inventoryService.create(businessId, email, request("Rice", "1", "kg", "10"));
        var beans1kg = inventoryService.create(businessId, email, request("Beans", "1", "kg", "10"));
        var rice2kg = inventoryService.create(businessId, email, request("Rice", "2", "kg", "20"));
        inventoryRepository.flush();

        assertThat(rice1kg.sku()).isEqualTo("1");
        assertThat(beans1kg.sku()).isEqualTo("1");
        assertThat(rice2kg.quantity()).isEqualByComparingTo("20");
    }

    @Test
    void expenseOptionsAreReadOnlyAndScopedToTheBusiness() {
        var rice1kg = inventoryService.create(businessId, email, request("Rice", "1", "kg", "10"));
        var beans = inventoryService.create(businessId, email, request("Beans", "1", "kg", "5"));
        var rice2kg = inventoryService.create(businessId, email, request("Rice", "2", "kg", "20"));
        Long otherBusiness = businessRepository.saveAndFlush(Business.builder().name("Other inventory").build()).getId();

        assertThat(inventoryRepository.findExpenseOptions(businessId))
                .extracting(InventoryExpenseOption::id)
                .containsExactly(beans.id(), rice1kg.id(), rice2kg.id());
        assertThat(inventoryRepository.findExpenseOption(rice2kg.id(), businessId)).hasValueSatisfying(item -> {
            assertThat(item.name()).isEqualTo("Rice");
            assertThat(item.quantity()).isEqualByComparingTo("20");
        });
        assertThat(inventoryRepository.findExpenseOptions(otherBusiness)).isEmpty();
        assertThat(inventoryRepository.findExpenseOption(rice2kg.id(), otherBusiness)).isEmpty();
    }

    @Test
    void theSameNameSkuAndUnitCannotBeAddedTwice() {
        inventoryService.create(businessId, email, request("Rice", "1", "kg", "10"));
        inventoryRepository.flush();

        assertThatThrownBy(() -> inventoryService.create(businessId, email, request("rice", "1.000", "KG", "5")))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void updateIgnoresTheCurrentItemButRejectsAnotherItemsIdentity() {
        var rice = inventoryService.create(businessId, email, request("Rice", "1", "kg", "10"));
        var beans = inventoryService.create(businessId, email, request("Beans", "1", "kg", "5"));

        var updated = inventoryService.update(businessId, rice.id(), request("rice", "1.000", "KG", "10"));
        assertThat(updated.name()).isEqualTo("rice");

        assertThatThrownBy(() -> inventoryService.update(businessId, beans.id(), request("RICE", "1", "kg", "5")))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void theDatabaseAlsoRejectsADuplicateNameSkuAndUnit() {
        inventoryService.create(businessId, email, request("Rice", "1", "kg", "10"));
        inventoryRepository.flush();

        Inventory duplicate = new Inventory();
        duplicate.setBusinessId(businessId);
        duplicate.setName("Rice");
        duplicate.setSku("1");
        duplicate.setUnit("kg");
        duplicate.setQuantity(BigDecimal.ONE);
        duplicate.setMinLevel(BigDecimal.ZERO);
        duplicate.setCategory(categoryRepository.findById(categoryId).orElseThrow());

        assertThatThrownBy(() -> inventoryRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private InventoryItemRequest request(String name, String sku, String unit, String quantity) {
        return new InventoryItemRequest(name, new BigDecimal(sku), categoryId, unit,
                new BigDecimal(quantity), BigDecimal.ONE, null);
    }
}
