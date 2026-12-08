package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.AdjustStockRequest;
import com.bizflow.bizflow.dto.DailyConsumption;
import com.bizflow.bizflow.dto.ItemConsumptionTotal;
import com.bizflow.bizflow.dto.ItemOption;
import com.bizflow.bizflow.dto.ItemUnitCost;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.RemoveStockRequest;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.AdjustmentReason;
import com.bizflow.bizflow.enums.RemovalReason;
import com.bizflow.bizflow.service.inventory.StockService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs the consumption aggregate queries against the real schema. */
@SpringBootTest
@Transactional
class ConsumptionQueryPersistenceTest {
    private static final LocalDate FROM = LocalDate.of(2026, 10, 1);
    private static final LocalDate TO = LocalDate.of(2026, 10, 31);

    @Autowired StockTransactionRepository repository;
    @Autowired StockService stockService;
    @Autowired AuthRepository authRepository;
    @Autowired BusinessRepository businessRepository;
    @Autowired StaffRepository staffRepository;
    @Autowired InventoryCategoryRepository categoryRepository;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired JdbcTemplate jdbc;

    private User manager;
    private Long businessId;
    private Inventory flour;
    private Inventory oil;

    @BeforeEach
    void setUp() {
        manager = createMember();
        businessId = authRepository.findBusinessIdByUserEmail(manager.getEmail());
        flour = createItem(businessId, "Flour", "kg", "500");
        oil = createItem(businessId, "Olive oil", "L", "100");
    }

    @Test
    void sumConsumedByItem_Should_CountEveryRemovalReasonInsideTheRangeOnly() {
        remove(flour, "10", RemovalReason.USED, LocalDate.of(2026, 10, 1));   // first day: counted
        remove(flour, "4", RemovalReason.WASTED, LocalDate.of(2026, 10, 15));
        remove(flour, "6", RemovalReason.SOLD, LocalDate.of(2026, 10, 31));   // last day: counted
        remove(flour, "99", RemovalReason.USED, LocalDate.of(2026, 9, 30));   // before the range
        remove(flour, "99", RemovalReason.USED, LocalDate.of(2026, 11, 1));   // after the range
        remove(oil, "3", RemovalReason.USED, LocalDate.of(2026, 10, 10));

        List<ItemConsumptionTotal> totals = repository.sumConsumedByItem(businessId, null, FROM, TO);

        assertThat(totals).hasSize(2);
        ItemConsumptionTotal flourTotal = find(totals, flour.getId());
        assertThat(flourTotal.name()).isEqualTo("Flour");
        assertThat(flourTotal.unit()).isEqualTo("kg");
        assertThat(flourTotal.total()).isEqualByComparingTo("20");
        assertThat(find(totals, oil.getId()).total()).isEqualByComparingTo("3");
    }

    @Test
    void sumConsumedByItem_Should_IgnoreOpeningReceiptsAndAdjustments() {
        stockService.recordNewItem(manager.getEmail(), flour);
        stockService.receive(manager.getEmail(), flour.getId(),
                new ReceiveStockRequest(new BigDecimal("50"), "Supplier A", LocalDate.of(2026, 10, 5), new BigDecimal("2.00")));
        stockService.adjust(manager.getEmail(), flour.getId(),
                new AdjustStockRequest(new BigDecimal("400"), AdjustmentReason.LOST, null));
        jdbc.update("UPDATE inventory_transactions SET transaction_date = ? WHERE item_id = ?",
                Date.valueOf(LocalDate.of(2026, 10, 6)), flour.getId());

        assertThat(repository.sumConsumedByItem(businessId, null, FROM, TO)).isEmpty();
    }

    @Test
    void sumConsumedByItem_Should_FilterToOneItem_When_ItemIdGiven() {
        remove(flour, "10", RemovalReason.USED, LocalDate.of(2026, 10, 2));
        remove(oil, "3", RemovalReason.USED, LocalDate.of(2026, 10, 2));

        List<ItemConsumptionTotal> totals = repository.sumConsumedByItem(businessId, oil.getId(), FROM, TO);

        assertThat(totals).extracting(ItemConsumptionTotal::itemId).containsExactly(oil.getId());
    }

    @Test
    void sumConsumedByItem_Should_NotSeeAnotherBusinessesRemovals() {
        User other = createMember();
        Long otherBusiness = authRepository.findBusinessIdByUserEmail(other.getEmail());
        Inventory othersFlour = createItem(otherBusiness, "Flour", "kg", "100");
        stockService.remove(other.getEmail(), othersFlour.getId(),
                new RemoveStockRequest(new BigDecimal("7"), RemovalReason.USED, null));
        backdateLatest(othersFlour, LocalDate.of(2026, 10, 3));

        assertThat(repository.sumConsumedByItem(businessId, null, FROM, TO)).isEmpty();
    }

    @Test
    void dailyConsumed_Should_SumEachDayForTheItemOldestFirst() {
        remove(flour, "2", RemovalReason.USED, LocalDate.of(2026, 10, 9));
        remove(flour, "5", RemovalReason.USED, LocalDate.of(2026, 10, 3));
        remove(flour, "1.5", RemovalReason.WASTED, LocalDate.of(2026, 10, 3));
        remove(oil, "8", RemovalReason.USED, LocalDate.of(2026, 10, 3));
        remove(flour, "9", RemovalReason.USED, LocalDate.of(2026, 11, 2));

        List<DailyConsumption> days = repository.dailyConsumed(businessId, flour.getId(), FROM, TO);

        assertThat(days).extracting(DailyConsumption::date)
                .containsExactly(LocalDate.of(2026, 10, 3), LocalDate.of(2026, 10, 9));
        assertThat(days.get(0).total()).isEqualByComparingTo("6.5");
        assertThat(days.get(1).total()).isEqualByComparingTo("2");
    }

    @Test
    void latestUnitCosts_Should_UseTheMostRecentReceiptPerItem() {
        receive(flour, "2.00", LocalDate.of(2026, 9, 1));
        receive(flour, "2.40", LocalDate.of(2026, 10, 1));
        receive(flour, "1.90", LocalDate.of(2026, 8, 1)); // recorded last, but an older receipt
        receive(oil, "8.00", LocalDate.of(2026, 9, 15));

        List<ItemUnitCost> costs = repository.latestUnitCosts(businessId);

        assertThat(costs).hasSize(2);
        assertThat(costs.stream().filter(c -> c.itemId().equals(flour.getId())).findFirst().orElseThrow().unitCost())
                .isEqualByComparingTo("2.40");
        assertThat(costs.stream().filter(c -> c.itemId().equals(oil.getId())).findFirst().orElseThrow().unitCost())
                .isEqualByComparingTo("8.00");
    }

    @Test
    void schema_Should_IndexTransactionsByBusinessTypeAndDate() {
        List<String> columns = jdbc.queryForList("""
                SELECT column_name FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'inventory_transactions'
                  AND index_name = 'idx_inventory_transactions_business_type_date'
                ORDER BY seq_in_index""", String.class);

        assertThat(columns).containsExactly("business_id", "type", "transaction_date");
    }

    @Test
    void averageOnHand_Should_WeightEachBalanceByTheDaysItWasHeld() {
        Inventory sugar = createItem(businessId, "Sugar", "kg", "0");
        Inventory rice = createItem(businessId, "Rice", "kg", "0");
        Inventory salt = createItem(businessId, "Salt", "kg", "0");
        LocalDate from = LocalDate.of(2026, 10, 1);
        LocalDate to = LocalDate.of(2026, 10, 10);   // 10 days

        // Sugar: 100 before the range, 80 from 3 Oct, 50 from 8 Oct -> (100*2 + 80*5 + 50*3) / 10 = 75
        receiveQuantity(sugar, "100", LocalDate.of(2026, 9, 20));
        remove(sugar, "20", RemovalReason.USED, LocalDate.of(2026, 10, 3));
        remove(sugar, "10", RemovalReason.USED, LocalDate.of(2026, 10, 8));
        remove(sugar, "20", RemovalReason.USED, LocalDate.of(2026, 10, 8)); // same day: the day ends on 50
        // Rice: 40 all along -> 40
        receiveQuantity(rice, "40", LocalDate.of(2026, 9, 1));
        // Salt: nothing until 10 arrive on 6 Oct -> (0*5 + 10*5) / 10 = 5
        receiveQuantity(salt, "10", LocalDate.of(2026, 10, 6));

        Map<Long, BigDecimal> averages = repository.averageOnHand(businessId, null, from, to).stream()
                .collect(Collectors.toMap(ItemAverageStock::itemId, ItemAverageStock::averageOnHand));

        assertThat(averages.get(sugar.getId())).isEqualByComparingTo("75");
        assertThat(averages.get(rice.getId())).isEqualByComparingTo("40");
        assertThat(averages.get(salt.getId())).isEqualByComparingTo("5");
        assertThat(repository.averageOnHand(businessId, rice.getId(), from, to))
                .extracting(ItemAverageStock::itemId).containsExactly(rice.getId());
    }

    @Test
    void findOptions_Should_SearchNamesInThisBusinessAlphabeticallyOnePageAtATime() {
        createItem(businessId, "Whole flour", "kg", "1");
        createItem(businessId, "50% off_salt", "kg", "1");
        createItem(businessId, "500g butter", "kg", "1");
        User other = createMember();
        createItem(authRepository.findBusinessIdByUserEmail(other.getEmail()), "Flour", "kg", "1");

        Slice<ItemOption> first = inventoryRepository.findOptions(businessId, "%flo%", PageRequest.of(0, 1));
        Slice<ItemOption> second = inventoryRepository.findOptions(businessId, "%flo%", PageRequest.of(1, 1));

        assertThat(first.getContent()).extracting(ItemOption::name).containsExactly("Flour");
        assertThat(first.getContent().get(0).unit()).isEqualTo("kg");
        assertThat(first.hasNext()).isTrue();
        assertThat(second.getContent()).extracting(ItemOption::name).containsExactly("Whole flour");
        assertThat(second.hasNext()).isFalse();
        assertThat(inventoryRepository.findOptions(businessId, "%50!%%", PageRequest.of(0, 10)).getContent())
                .extracting(ItemOption::name).containsExactly("50% off_salt");
    }

    private void receiveQuantity(Inventory item, String quantity, LocalDate on) {
        stockService.receive(manager.getEmail(), item.getId(),
                new ReceiveStockRequest(new BigDecimal(quantity), "Supplier A", on, BigDecimal.ONE));
    }

    private void remove(Inventory item, String quantity, RemovalReason reason, LocalDate on) {
        stockService.remove(manager.getEmail(), item.getId(), new RemoveStockRequest(new BigDecimal(quantity), reason, null));
        backdateLatest(item, on);
    }

    private void receive(Inventory item, String unitCost, LocalDate on) {
        stockService.receive(manager.getEmail(), item.getId(),
                new ReceiveStockRequest(BigDecimal.ONE, "Supplier A", on, new BigDecimal(unitCost)));
    }

    // Removals are always dated today, so move the newest one to the date the test needs
    private void backdateLatest(Inventory item, LocalDate on) {
        jdbc.update("UPDATE inventory_transactions SET transaction_date = ? WHERE id = "
                + "(SELECT id FROM (SELECT MAX(id) AS id FROM inventory_transactions WHERE item_id = ?) latest)",
                Date.valueOf(on), item.getId());
    }

    private static ItemConsumptionTotal find(List<ItemConsumptionTotal> totals, Long itemId) {
        return totals.stream().filter(t -> t.itemId().equals(itemId)).findFirst().orElseThrow();
    }

    private User createMember() {
        User user = new User();
        user.setEmail("consumption-" + UUID.randomUUID() + "@example.com");
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        user = authRepository.saveAndFlush(user);
        Business business = businessRepository.saveAndFlush(Business.builder().name("Consumption test").build());
        Staff staff = Staff.builder().firstName("Test").lastName("User").userId(user.getId()).build();
        staff.setBusinessId(business.getId());
        staffRepository.saveAndFlush(staff);
        return user;
    }

    private Inventory createItem(Long businessId, String name, String unit, String quantity) {
        InventoryCategory category = new InventoryCategory();
        category.setName("Dry goods " + UUID.randomUUID());
        category.setBusinessId(businessId);
        category = categoryRepository.saveAndFlush(category);

        Inventory item = new Inventory();
        item.setBusinessId(businessId);
        item.setName(name);
        item.setSku("1");
        item.setUnit(unit);
        item.setMinLevel(new BigDecimal("10"));
        item.setQuantity(new BigDecimal(quantity));
        item.setCategory(category);
        return inventoryRepository.saveAndFlush(item);
    }
}
