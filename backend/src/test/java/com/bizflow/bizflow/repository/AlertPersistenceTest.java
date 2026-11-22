package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.Alert;
import com.bizflow.bizflow.entity.AlertRead;
import com.bizflow.bizflow.entity.Business;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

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
