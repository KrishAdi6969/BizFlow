package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.Alert;
import com.bizflow.bizflow.entity.AlertRead;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Integration tests verifying the alerts and alert_reads schema, ordering, tenant isolation, and per-user read state. */
@SpringBootTest
@Transactional
class AlertPersistenceTest {

    @Autowired AlertRepository alertRepository;
    @Autowired AlertReadRepository alertReadRepository;
    @Autowired BusinessRepository businessRepository;
    @Autowired AuthRepository authRepository;
    @Autowired InventoryCategoryRepository categoryRepository;
    @Autowired InventoryRepository inventoryRepository;

    private Long businessId;
    private Long otherBusinessId;
    private Long userAId;
    private Long userBId;

    @BeforeEach
    void setUp() {
        businessId = businessRepository.saveAndFlush(Business.builder().name("Alert Business A").build()).getId();
        otherBusinessId = businessRepository.saveAndFlush(Business.builder().name("Alert Business B").build()).getId();
        userAId = saveUser("alert-a-" + UUID.randomUUID() + "@example.com");
        userBId = saveUser("alert-b-" + UUID.randomUUID() + "@example.com");
    }

    @Test
    void listsBusinessAlertsNewestFirstWithPerUserReadState() {
        Alert older = saveAlert(businessId, AlertCategory.INVENTORY, AlertSeverity.WARNING,
                "Low stock: Flour", "Flour dropped below minimum level.");
        Alert newer = saveAlert(businessId, AlertCategory.COMPLIANCE, AlertSeverity.CRITICAL,
                "Pending audit fix", "Resolve sanitation finding #4.");
        saveAlert(otherBusinessId, AlertCategory.SYSTEM, AlertSeverity.INFO,
                "Other tenant alert", "Must not leak across businesses.");

        // Only user A reads the older alert; user B must still see both as unread.
        alertReadRepository.saveAndFlush(AlertRead.of(older.getId(), userAId));

        List<AlertWithReadState> forUserA = alertRepository.findWithReadStateByBusinessId(
                businessId, userAId, PageRequest.of(0, 20));
        List<AlertWithReadState> forUserB = alertRepository.findWithReadStateByBusinessId(
                businessId, userBId, PageRequest.of(0, 20));

        assertThat(forUserA).hasSize(2);
        assertThat(forUserA.get(0).alert().getId()).isEqualTo(newer.getId());
        assertThat(forUserA.get(0).read()).isFalse();
        assertThat(forUserA.get(1).alert().getId()).isEqualTo(older.getId());
        assertThat(forUserA.get(1).read()).isTrue();

        assertThat(forUserB).hasSize(2);
        assertThat(forUserB).allMatch(row -> !row.read());
    }

    @Test
    void countsUnreadAlertsIndependentlyPerUserAndBusiness() {
        Alert first = saveAlert(businessId, AlertCategory.INVENTORY, AlertSeverity.WARNING,
                "Low stock: Sugar", "Sugar is low.");
        Alert second = saveAlert(businessId, AlertCategory.INVENTORY, AlertSeverity.CRITICAL,
                "Out of stock: Salt", "Salt reached 0.");
        saveAlert(otherBusinessId, AlertCategory.INVENTORY, AlertSeverity.WARNING,
                "Other business low stock", "Ignored for business A.");

        assertThat(alertRepository.countUnreadByBusinessIdAndUserId(businessId, userAId)).isEqualTo(2);
        assertThat(alertRepository.countUnreadByBusinessIdAndUserId(businessId, userBId)).isEqualTo(2);

        alertReadRepository.saveAndFlush(AlertRead.of(first.getId(), userAId));

        assertThat(alertRepository.countUnreadByBusinessIdAndUserId(businessId, userAId)).isEqualTo(1);
        assertThat(alertRepository.countUnreadByBusinessIdAndUserId(businessId, userBId)).isEqualTo(2);
        assertThat(alertRepository.findUnreadAlertIdsByBusinessIdAndUserId(businessId, userAId))
                .containsExactly(second.getId());
    }

    /** Checks filtering alerts by date window, alert category, and product (inventory) category. */
    @Test
    void filtersAlertsByDateWindowCategoryAndProductType() {
        InventoryCategory baking = saveCategory("Baking");
        InventoryCategory dairy = saveCategory("Dairy");
        Inventory flour = saveInventoryItem("Flour", baking);
        Inventory milk = saveInventoryItem("Milk", dairy);

        Alert flourAlert = saveAlertWithRef(businessId, AlertCategory.INVENTORY, AlertSeverity.WARNING,
                "Low stock: Flour", "Flour is low.", "INVENTORY_ITEM", flour.getId());
        Alert milkAlert = saveAlertWithRef(businessId, AlertCategory.INVENTORY, AlertSeverity.WARNING,
                "Low stock: Milk", "Milk is low.", "INVENTORY_ITEM", milk.getId());

        // Filter by product type (Baking) returns only Flour's alert
        List<AlertWithReadState> bakingAlerts = alertRepository.findFilteredWithReadState(
                new AlertRepository.ReadCriteria(businessId, userAId, null, null, null, baking.getId()), PageRequest.of(0, 20));
        assertThat(bakingAlerts).extracting(r -> r.alert().getId()).containsExactly(flourAlert.getId());

        // Filter by a future "from" timestamp excludes older alerts
        Timestamp futureCutoff = Timestamp.from(Instant.now().plusSeconds(3600));
        List<AlertWithReadState> noneInFuture = alertRepository.findFilteredWithReadState(
                new AlertRepository.ReadCriteria(businessId, userAId, futureCutoff, null, null, null), PageRequest.of(0, 20));
        assertThat(noneInFuture).isEmpty();

        // Filter by category INVENTORY returns both
        List<AlertWithReadState> inventoryAlerts = alertRepository.findFilteredWithReadState(
                new AlertRepository.ReadCriteria(businessId, userAId, null, null, AlertCategory.INVENTORY, null), PageRequest.of(0, 20));
        assertThat(inventoryAlerts).extracting(r -> r.alert().getId())
                .containsExactlyInAnyOrder(flourAlert.getId(), milkAlert.getId());
    }

    private InventoryCategory saveCategory(String name) {
        InventoryCategory cat = new InventoryCategory();
        cat.setBusinessId(businessId);
        cat.setName(name + " " + UUID.randomUUID());
        return categoryRepository.saveAndFlush(cat);
    }

    private Inventory saveInventoryItem(String name, InventoryCategory category) {
        Inventory item = new Inventory();
        item.setBusinessId(businessId);
        item.setName(name);
        item.setSku("1");
        item.setUnit("kg");
        item.setQuantity(BigDecimal.ONE);
        item.setMinLevel(BigDecimal.TEN);
        item.setCategory(category);
        return inventoryRepository.saveAndFlush(item);
    }

    private Alert saveAlertWithRef(Long tenantId, AlertCategory category, AlertSeverity severity,
                                   String title, String message, String refType, Long refId) {
        Alert alert = new Alert();
        alert.setBusinessId(tenantId);
        alert.setCategory(category);
        alert.setSeverity(severity);
        alert.setTitle(title);
        alert.setMessage(message);
        alert.setReferenceType(refType);
        alert.setReferenceId(refId);
        return alertRepository.saveAndFlush(alert);
    }

    private Long saveUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        return authRepository.saveAndFlush(user).getId();
    }

    private Alert saveAlert(Long tenantId, AlertCategory category, AlertSeverity severity, String title, String message) {
        Alert alert = new Alert();
        alert.setBusinessId(tenantId);
        alert.setCategory(category);
        alert.setSeverity(severity);
        alert.setTitle(title);
        alert.setMessage(message);
        return alertRepository.saveAndFlush(alert);
    }
}
