package com.bizflow.bizflow.service;

import com.bizflow.bizflow.service.analytics.ProcurementAnomalyService;
import com.bizflow.bizflow.service.inventory.StockService;
import com.bizflow.bizflow.dto.AnomalyReview;
import com.bizflow.bizflow.dto.ProcurementAnomaly;
import com.bizflow.bizflow.dto.ProcurementAnomalyReport;
import com.bizflow.bizflow.dto.ReceiveStockRequest;
import com.bizflow.bizflow.dto.ReviewAnomalyRequest;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.Inventory;
import com.bizflow.bizflow.entity.InventoryCategory;
import com.bizflow.bizflow.entity.Staff;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.AnomalyReviewOutcome;
import com.bizflow.bizflow.enums.AnomalyType;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.repository.BusinessRepository;
import com.bizflow.bizflow.repository.InventoryCategoryRepository;
import com.bizflow.bizflow.repository.InventoryRepository;
import com.bizflow.bizflow.repository.StaffRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs anomaly detection and reviews against the real database. */
@SpringBootTest
@Transactional
class ProcurementAnomalyPersistenceTest {
    private static final LocalDate START = LocalDate.of(2026, 11, 1);
    private static final LocalDate END = LocalDate.of(2026, 11, 30);

    @Autowired ProcurementAnomalyService anomalyService;
    @Autowired StockService stockService;
    @Autowired AuthRepository authRepository;
    @Autowired BusinessRepository businessRepository;
    @Autowired StaffRepository staffRepository;
    @Autowired InventoryCategoryRepository categoryRepository;
    @Autowired InventoryRepository inventoryRepository;

    @Test
    void flagsUnusualPurchasesAndKeepsReviewedOnesInTheHistory() {
        User manager = createMember("Alex", "Manager");
        Long businessId = authRepository.findBusinessIdByUserEmail(manager.getEmail());
        Inventory flour = createItem(businessId, "Flour");

        receive(manager, flour, "10", LocalDate.of(2026, 10, 1), "2.00");
        receive(manager, flour, "10", LocalDate.of(2026, 10, 10), "2.00");
        receive(manager, flour, "10", LocalDate.of(2026, 10, 20), "2.00");
        receive(manager, flour, "12", LocalDate.of(2026, 11, 3), "2.00"); // ordinary
        receive(manager, flour, "40", LocalDate.of(2026, 11, 9), "2.00"); // 4× the usual quantity

        // Another business's purchases must never show up
        User otherManager = createMember("Other", "Manager");
        Inventory othersFlour = createItem(authRepository.findBusinessIdByUserEmail(otherManager.getEmail()), "Flour");
        receive(otherManager, othersFlour, "1", LocalDate.of(2026, 10, 1), "2.00");
        receive(otherManager, othersFlour, "1", LocalDate.of(2026, 10, 2), "2.00");
        receive(otherManager, othersFlour, "1", LocalDate.of(2026, 10, 3), "2.00");
        receive(otherManager, othersFlour, "90", LocalDate.of(2026, 11, 9), "2.00");

        ProcurementAnomalyReport report = anomalyService.anomalies(manager.getEmail(), START, END);

        assertThat(report.anomalies()).singleElement().satisfies(a -> {
            assertThat(a.itemName()).isEqualTo("Flour");
            assertThat(a.purchaser()).isEqualTo("Alex Manager");
            assertThat(a.date()).isEqualTo(LocalDate.of(2026, 11, 9));
            assertThat(a.amount()).isEqualByComparingTo("80.00");
            assertThat(a.types()).contains(AnomalyType.HIGH_QUANTITY, AnomalyType.HIGH_SPEND);
            assertThat(a.reasons()).hasSize(a.types().size());
        });
        ProcurementAnomaly anomaly = report.anomalies().get(0);

        AnomalyReview review = anomalyService.review(manager.getEmail(), anomaly.transactionId(),
                new ReviewAnomalyRequest(AnomalyReviewOutcome.VALID, "  Holiday catering order  "));

        assertThat(review.outcome()).isEqualTo(AnomalyReviewOutcome.VALID);
        assertThat(review.note()).isEqualTo("Holiday catering order");
        assertThat(review.reviewedBy()).isEqualTo("Alex Manager");
        assertThat(review.itemName()).isEqualTo("Flour");
        assertThat(review.amount()).isEqualByComparingTo("80.00");
        assertThat(review.types()).isEqualTo(anomaly.types());
        assertThat(review.reasons()).isEqualTo(anomaly.reasons());

        // Reviewed anomalies leave the open list but stay in the audit history
        assertThat(anomalyService.anomalies(manager.getEmail(), START, END).anomalies()).isEmpty();
        assertThat(anomalyService.reviews(manager.getEmail())).singleElement()
                .satisfies(r -> assertThat(r.transactionId()).isEqualTo(anomaly.transactionId()));
        assertThat(anomalyService.reviews(otherManager.getEmail())).isEmpty();

        assertThatThrownBy(() -> anomalyService.review(manager.getEmail(), anomaly.transactionId(),
                new ReviewAnomalyRequest(AnomalyReviewOutcome.ERROR, null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        // Another business cannot review this business's purchase
        assertThatThrownBy(() -> anomalyService.review(otherManager.getEmail(), anomaly.transactionId(),
                new ReviewAnomalyRequest(AnomalyReviewOutcome.ERROR, null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void anOrdinaryPurchaseIsNotFlaggedAndAnUnknownPurchaseCannotBeReviewed() {
        User manager = createMember("Alex", "Manager");
        Inventory flour = createItem(authRepository.findBusinessIdByUserEmail(manager.getEmail()), "Flour");
        receive(manager, flour, "10", LocalDate.of(2026, 11, 3), "2.00");

        assertThat(anomalyService.anomalies(manager.getEmail(), START, END).anomalies()).isEmpty();
        assertThatThrownBy(() -> anomalyService.review(manager.getEmail(), Long.MAX_VALUE,
                new ReviewAnomalyRequest(AnomalyReviewOutcome.VALID, null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private void receive(User user, Inventory item, String quantity, LocalDate date, String unitCost) {
        stockService.receive(user.getEmail(), item.getId(),
                new ReceiveStockRequest(new BigDecimal(quantity), "Harbour Dry Goods", date, new BigDecimal(unitCost)));
    }

    private User createMember(String firstName, String lastName) {
        User user = new User();
        user.setEmail("anomaly-" + UUID.randomUUID() + "@example.com");
        user.setPassword("unused-test-password");
        user.setEnabled(true);
        user.setAccountLocked(false);
        user = authRepository.saveAndFlush(user);
        Business business = businessRepository.saveAndFlush(
                Business.builder().name("Anomaly integration test").build());
        Staff staff = Staff.builder().firstName(firstName).lastName(lastName).userId(user.getId()).build();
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
