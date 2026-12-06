package com.bizflow.bizflow.service;

import com.bizflow.bizflow.service.analytics.ProcurementAnalysisService;
import com.bizflow.bizflow.service.inventory.StockService;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse;
import com.bizflow.bizflow.dto.ProcurementSpendingResponse.Breakdown;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.RemovalReason;
import com.bizflow.bizflow.enums.SpendingGroupBy;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs the procurement query against the real database: only this business's stock receipts count. */
@SpringBootTest
@Transactional
class ProcurementAnalysisPersistenceTest {
    private static final LocalDate START = LocalDate.of(2026, 11, 1);
    private static final LocalDate END = LocalDate.of(2026, 11, 30);

    @Autowired ProcurementAnalysisService procurementAnalysisService;
    @Autowired StockService stockService;
    @Autowired AuthRepository authRepository;
    @Autowired BusinessRepository businessRepository;
    @Autowired StaffRepository staffRepository;
    @Autowired InventoryCategoryRepository categoryRepository;
    @Autowired InventoryRepository inventoryRepository;

    @Test
    void sumsReceivedStockAtUnitCostBySupplierAndCategoryForTheBusinessOnly() {
        User manager = createMember();
        Long businessId = authRepository.findBusinessIdByUserEmail(manager.getEmail());
        Inventory flour = createItem(businessId, "Flour", "Dry goods");
        Inventory milk = createItem(businessId, "Milk", "Dairy");

        // This period: 10 × 2.50 + 4 × 5.00 + 2 × 1.25 = 47.50
        receive(manager, flour, "10", "Harbour Dry Goods", LocalDate.of(2026, 11, 3), "2.50");
        receive(manager, milk, "4", "Maritime Dairy", LocalDate.of(2026, 11, 10), "5.00");
        receive(manager, milk, "2", null, LocalDate.of(2026, 11, 30), "1.25");
        // Previous period (Oct 2 – Oct 31): 5 × 2.00 = 10.00
        receive(manager, flour, "5", "Harbour Dry Goods", LocalDate.of(2026, 10, 15), "2.00");
        // Outside both periods
        receive(manager, flour, "100", "Harbour Dry Goods", LocalDate.of(2026, 9, 1), "9.99");
        // Removing stock is not spending
        stockService.remove(manager.getEmail(), flour.getId(),
                new RemoveStockRequest(new BigDecimal("3"), RemovalReason.USED, null));

        // Another business's purchases must never show up
        User otherManager = createMember();
        Inventory othersFlour = createItem(authRepository.findBusinessIdByUserEmail(otherManager.getEmail()),
                "Flour", "Dry goods");
        receive(otherManager, othersFlour, "50", "Harbour Dry Goods", LocalDate.of(2026, 11, 5), "3.00");

        ProcurementSpendingResponse response =
                procurementAnalysisService.spending(manager.getEmail(), START, END, SpendingGroupBy.MONTH);

        assertThat(response.total()).isEqualByComparingTo("47.50");
        assertThat(response.previousTotal()).isEqualByComparingTo("10.00");
        assertThat(response.changePercent()).isEqualByComparingTo("375.0");
        assertThat(response.purchaseCount()).isEqualTo(3);
        assertThat(response.series()).hasSize(1);
        assertThat(response.series().get(0).total()).isEqualByComparingTo("47.50");

        assertThat(response.suppliers()).extracting(Breakdown::name)
                .containsExactly("Harbour Dry Goods", "Maritime Dairy", "Unknown supplier");
        assertThat(response.suppliers().get(0).total()).isEqualByComparingTo("25.00");
        assertThat(response.suppliers().get(0).changePercent()).isEqualByComparingTo("150.0");

        assertThat(response.categories()).extracting(Breakdown::name)
                .containsExactly(flour.getCategory().getName(), milk.getCategory().getName());
        assertThat(response.categories().get(1).total()).isEqualByComparingTo("22.50");
    }

    private void receive(User user, Inventory item, String quantity, String supplier, LocalDate date, String unitCost) {
        stockService.receive(user.getEmail(), item.getId(),
                new ReceiveStockRequest(new BigDecimal(quantity), supplier, date, new BigDecimal(unitCost)));
    }

    private User createMember() {
        User user = new User();
        user.setEmail("procurement-" + UUID.randomUUID() + "@example.com");
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        user = authRepository.saveAndFlush(user);
        Business business = businessRepository.saveAndFlush(
                Business.builder().name("Procurement integration test").build());
        Staff staff = Staff.builder().firstName("Test").lastName("User").userId(user.getId()).build();
        staff.setBusinessId(business.getId());
        staffRepository.saveAndFlush(staff);
        return user;
    }

    private Inventory createItem(Long businessId, String name, String categoryName) {
        InventoryCategory category = new InventoryCategory();
        // Category names are unique per business, so give each test item its own
        category.setName(categoryName + " " + UUID.randomUUID());
        category.setBusinessId(businessId);
        category = categoryRepository.saveAndFlush(category);

        Inventory item = new Inventory();
        item.setBusinessId(businessId);
        item.setName(name);
        item.setSku("1");
        item.setUnit("kg");
        item.setMinLevel(new BigDecimal("1"));
        item.setQuantity(new BigDecimal("0"));
        item.setCategory(category);
        return inventoryRepository.saveAndFlush(item);
    }
}
