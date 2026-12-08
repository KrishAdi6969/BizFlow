package com.bizflow.bizflow.service;

import com.bizflow.bizflow.service.analytics.InventoryForecastService;
import com.bizflow.bizflow.service.inventory.StockService;
import com.bizflow.bizflow.dto.InventoryForecast;
import com.bizflow.bizflow.dto.ItemForecast;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.ForecastStatus;
import com.bizflow.bizflow.enums.RemovalReason;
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

/** Runs the forecast against the real database, so the usage query and live updates are covered. */
@SpringBootTest
@Transactional
class InventoryForecastPersistenceTest {
    @Autowired InventoryForecastService forecastService;
    @Autowired StockService stockService;
    @Autowired AuthRepository authRepository;
    @Autowired BusinessRepository businessRepository;
    @Autowired StaffRepository staffRepository;
    @Autowired InventoryCategoryRepository categoryRepository;
    @Autowired InventoryRepository inventoryRepository;

    @Test
    void forecastsFromRecordedConsumptionAndUpdatesWhenStockChanges() {
        User manager = createMember();
        Long businessId = authRepository.findBusinessIdByUserEmail(manager.getEmail());
        Inventory flour = createItem(businessId, "Flour");
        Inventory salt = createItem(businessId, "Salt");
        LocalDate today = LocalDate.now();

        // Flour: history starts 9 days ago (10 days), 20 used in 4 removals → 2 a day; 20 left → 10 days
        receive(manager, flour, "40", today.minusDays(9));
        for (int i = 0; i < 4; i++) {
            remove(manager, flour, "5");
        }
        // Salt: only received, never used yet, and only today → insufficient data
        receive(manager, salt, "10", today);

        // Another business's stock must never show up
        User other = createMember();
        createItem(authRepository.findBusinessIdByUserEmail(other.getEmail()), "Other flour");

        InventoryForecast forecast = forecastService.forecast(manager.getEmail(), 14);

        assertThat(forecast.items()).extracting(ItemForecast::name).containsExactly("Flour", "Salt");
        ItemForecast f = forecast.items().get(0);
        assertThat(f.historyDays()).isEqualTo(10);
        assertThat(f.removals()).isEqualTo(4);
        assertThat(f.dailyUsage()).isEqualByComparingTo("2.00");
        assertThat(f.daysLeft()).isEqualByComparingTo("10.0");
        assertThat(f.depletionDate()).isEqualTo(today.plusDays(10));
        assertThat(f.status()).isEqualTo(ForecastStatus.RUNS_OUT_SOON);
        assertThat(forecast.items().get(1).status()).isEqualTo(ForecastStatus.INSUFFICIENT_DATA);
        assertThat(forecast.atRiskCount()).isEqualTo(1);

        // A shorter warning period no longer highlights Flour
        assertThat(forecastService.forecast(manager.getEmail(), 7).items().get(0).atRisk()).isFalse();

        // New stock is reflected straight away: 60 on hand at 2 a day lasts 30 days
        receive(manager, flour, "40", today);
        ItemForecast restocked = forecastService.forecast(manager.getEmail(), 14).items().stream()
                .filter(i -> i.name().equals("Flour")).findFirst().orElseThrow();
        assertThat(restocked.daysLeft()).isEqualByComparingTo("30.0");
        assertThat(restocked.status()).isEqualTo(ForecastStatus.OK);
    }

    private void receive(User user, Inventory item, String quantity, LocalDate date) {
        stockService.receive(user.getEmail(), item.getId(),
                new ReceiveStockRequest(new BigDecimal(quantity), "Harbour", date, new BigDecimal("2.00")));
    }

    private void remove(User user, Inventory item, String quantity) {
        stockService.remove(user.getEmail(), item.getId(),
                new RemoveStockRequest(new BigDecimal(quantity), RemovalReason.USED, null));
    }

    private User createMember() {
        User user = new User();
        user.setEmail("forecast-" + UUID.randomUUID() + "@example.com");
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        user = authRepository.saveAndFlush(user);
        Business business = businessRepository.saveAndFlush(
                Business.builder().name("Forecast integration test").build());
        Staff staff = Staff.builder().firstName("Test").lastName("User").userId(user.getId()).build();
        staff.setBusinessId(business.getId());
        staffRepository.saveAndFlush(staff);
        return user;
    }

    private Inventory createItem(Long businessId, String name) {
        InventoryCategory category = new InventoryCategory();
        category.setName("Dry goods " + UUID.randomUUID());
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
