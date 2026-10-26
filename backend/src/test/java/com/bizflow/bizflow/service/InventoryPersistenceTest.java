package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.InventoryItemRequest;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.InventoryCategory;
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

    private Long businessId;
    private Long categoryId;

    @BeforeEach
    void setUp() {
        businessId = businessRepository.saveAndFlush(Business.builder().name("Inventory integration test").build()).getId();
        InventoryCategory category = new InventoryCategory();
        category.setName("Grains " + UUID.randomUUID());
        category.setBusinessId(businessId);
        categoryId = categoryRepository.saveAndFlush(category).getId();
    }

    @Test
    void skusCanRepeatAcrossItemsAndPackSizesOfOneItem() {
        var rice1kg = inventoryService.create(businessId, request("Rice", "1", "kg", "10"));
        var beans1kg = inventoryService.create(businessId, request("Beans", "1", "kg", "10"));
        var rice2kg = inventoryService.create(businessId, request("Rice", "2", "kg", "20"));
        inventoryRepository.flush();

        assertThat(rice1kg.sku()).isEqualTo("1");
        assertThat(beans1kg.sku()).isEqualTo("1");
        assertThat(rice2kg.quantity()).isEqualByComparingTo("20");
    }

    @Test
    void theSameNameSkuAndUnitCannotBeAddedTwice() {
        inventoryService.create(businessId, request("Rice", "1", "kg", "10"));
        inventoryRepository.flush();

        assertThatThrownBy(() -> inventoryService.create(businessId, request("rice", "1.000", "KG", "5")))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void theDatabaseAlsoRejectsADuplicateNameSkuAndUnit() {
        inventoryService.create(businessId, request("Rice", "1", "kg", "10"));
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
