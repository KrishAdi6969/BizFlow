package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AdjustStockRequest;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.AdjustmentReason;
import com.bizflow.bizflow.enums.RemovalReason;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class StockPersistenceTest {
    @Autowired StockService stockService;
    @Autowired AuthRepository authRepository;
    @Autowired BusinessRepository businessRepository;
    @Autowired StaffRepository staffRepository;
    @Autowired InventoryCategoryRepository categoryRepository;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired JdbcTemplate jdbc;

    @Test
    void receivingStockUpdatesQuantityOnHandAndStoresTheTransaction() {
        User manager = createMember();
        Inventory flour = createItem(authRepository.findBusinessIdByUserEmail(manager.getEmail()), "3");
        LocalDate receivedOn = LocalDate.now().minusDays(1);

        var response = stockService.receive(manager.getEmail(), flour.getId(),
                new ReceiveStockRequest(new BigDecimal("20.5"), "Supplier A", receivedOn, new BigDecimal("2.50")));

        assertThat(jdbc.queryForObject("SELECT quantity FROM inventory WHERE item_id = ?", BigDecimal.class, flour.getId()))
                .isEqualByComparingTo("23.5");
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT * FROM inventory_transactions WHERE id = ?", response.id());
        assertThat(row.get("item_id")).isEqualTo(flour.getId());
        assertThat(row.get("user_id")).isEqualTo(manager.getId());
        assertThat(row.get("type")).isEqualTo("RECEIVE");
        assertThat((BigDecimal) row.get("quantity_change")).isEqualByComparingTo("20.5");
        assertThat((BigDecimal) row.get("quantity_before")).isEqualByComparingTo("3");
        assertThat((BigDecimal) row.get("quantity_after")).isEqualByComparingTo("23.5");
        assertThat(row.get("supplier")).isEqualTo("Supplier A");
        assertThat((BigDecimal) row.get("unit_cost")).isEqualByComparingTo("2.50");
        assertThat(row.get("transaction_date")).isEqualTo(Date.valueOf(receivedOn));
        assertThat(row.get("created_at")).isNotNull();
        assertThat(response.createdAt()).isNotNull();
    }

    @Test
    void cannotReceiveStockForAnotherBusinessesItem() {
        User manager = createMember();
        User otherManager = createMember();
        Inventory othersItem = createItem(authRepository.findBusinessIdByUserEmail(otherManager.getEmail()), "3");

        assertThatThrownBy(() -> stockService.receive(manager.getEmail(), othersItem.getId(),
                new ReceiveStockRequest(new BigDecimal("5"), null, LocalDate.now(), new BigDecimal("1.00"))))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(jdbc.queryForObject("SELECT quantity FROM inventory WHERE item_id = ?", BigDecimal.class, othersItem.getId()))
                .isEqualByComparingTo("3");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_transactions WHERE item_id = ?",
                Integer.class, othersItem.getId())).isZero();
    }

    @Test
    void removingStockDeductsQuantityOnHandAndStoresTheReasonAndNote() {
        User manager = createMember();
        Inventory flour = createItem(authRepository.findBusinessIdByUserEmail(manager.getEmail()), "10");

        var response = stockService.remove(manager.getEmail(), flour.getId(),
                new RemoveStockRequest(new BigDecimal("4.25"), RemovalReason.WASTED, "Spilled"));

        assertThat(jdbc.queryForObject("SELECT quantity FROM inventory WHERE item_id = ?", BigDecimal.class, flour.getId()))
                .isEqualByComparingTo("5.75");
        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM inventory_transactions WHERE id = ?", response.id());
        assertThat(row.get("type")).isEqualTo("REMOVE");
        assertThat(row.get("user_id")).isEqualTo(manager.getId());
        assertThat((BigDecimal) row.get("quantity_change")).isEqualByComparingTo("-4.25");
        assertThat((BigDecimal) row.get("quantity_after")).isEqualByComparingTo("5.75");
        assertThat(row.get("reason")).isEqualTo("WASTED");
        assertThat(row.get("note")).isEqualTo("Spilled");
        assertThat(row.get("transaction_date")).isEqualTo(Date.valueOf(LocalDate.now()));
    }

    @Test
    void adjustingStockStoresPreviousAndNewQuantityReasonDateAndUser() {
        User manager = createMember();
        Inventory oil = createItem(authRepository.findBusinessIdByUserEmail(manager.getEmail()), "12");

        var response = stockService.adjust(manager.getEmail(), oil.getId(),
                new AdjustStockRequest(new BigDecimal("11"), AdjustmentReason.DAMAGED, "Cracked bottle"));

        assertThat(jdbc.queryForObject("SELECT quantity FROM inventory WHERE item_id = ?", BigDecimal.class, oil.getId()))
                .isEqualByComparingTo("11");
        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM inventory_transactions WHERE id = ?", response.id());
        assertThat(row.get("type")).isEqualTo("ADJUST");
        assertThat((BigDecimal) row.get("quantity_before")).isEqualByComparingTo("12");
        assertThat((BigDecimal) row.get("quantity_after")).isEqualByComparingTo("11");
        assertThat((BigDecimal) row.get("quantity_change")).isEqualByComparingTo("-1");
        assertThat(row.get("reason")).isEqualTo("DAMAGED");
        assertThat(row.get("note")).isEqualTo("Cracked bottle");
        assertThat(row.get("user_id")).isEqualTo(manager.getId());
        assertThat(row.get("transaction_date")).isEqualTo(Date.valueOf(LocalDate.now()));
    }

    private User createMember() {
        User user = new User();
        user.setEmail("stock-" + UUID.randomUUID() + "@example.com");
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        user = authRepository.saveAndFlush(user);
        Business business = businessRepository.saveAndFlush(Business.builder().name("Stock integration test").build());
        Staff staff = Staff.builder().firstName("Test").lastName("User").userId(user.getId()).build();
        staff.setBusinessId(business.getId());
        staffRepository.saveAndFlush(staff);
        return user;
    }

    private Inventory createItem(Long businessId, String quantity) {
        InventoryCategory category = new InventoryCategory();
        category.setName("Dry goods");
        category.setBusinessId(businessId);
        category = categoryRepository.saveAndFlush(category);

        Inventory item = new Inventory();
        item.setBusinessId(businessId);
        item.setName("Flour");
        item.setUnit("kg");
        item.setMinLevel(new BigDecimal("10"));
        item.setQuantity(new BigDecimal(quantity));
        item.setCategory(category);
        return inventoryRepository.saveAndFlush(item);
    }
}
