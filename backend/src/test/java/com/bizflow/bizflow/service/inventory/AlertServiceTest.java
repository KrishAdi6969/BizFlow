package com.bizflow.bizflow.service.inventory;

import com.bizflow.bizflow.dto.AlertDraft;
import com.bizflow.bizflow.dto.AlertFilter;
import com.bizflow.bizflow.dto.AlertResponse;
import com.bizflow.bizflow.dto.UnreadAlertCountResponse;
import com.bizflow.bizflow.entity.Alert;
import com.bizflow.bizflow.entity.AlertRead;
import com.bizflow.bizflow.entity.AlertReadId;
import com.bizflow.bizflow.entity.auth.User;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;
import com.bizflow.bizflow.repository.AlertReadRepository;
import com.bizflow.bizflow.repository.AlertRepository;
import com.bizflow.bizflow.repository.AlertWithReadState;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.service.BusinessMembershipService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit tests for AlertService using mocked repositories (no real database). */
@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    private static final String EMAIL = "manager@example.com";
    private static final long BUSINESS_ID = 7L;
    private static final long USER_ID = 3L;
    private static final Instant CREATED_AT = Instant.parse("2026-11-22T18:00:00Z");

    @Mock AlertRepository alertRepository;
    @Mock AlertReadRepository alertReadRepository;
    @Mock AuthRepository authRepository;

    private AlertService service;

    /** Creates a fresh AlertService with mocked repositories before each test. */
    @BeforeEach
    void setUp() {
        service = new AlertService(alertRepository, alertReadRepository, new BusinessMembershipService(authRepository));
    }

    /** Checks that listing alerts returns all alert fields and the user's read flag. */
    @Test
    void listAlertsReturnsMappedResponsesWithPerUserReadState() {
        givenActiveMember();
        Alert alert = sampleAlert(10L, AlertCategory.INVENTORY, AlertSeverity.WARNING,
                "Low stock: Flour", "Flour is at 3 kg (min: 5 kg).");
        when(alertRepository.findFilteredWithReadState(
                new AlertRepository.ReadCriteria(BUSINESS_ID, USER_ID, null, null, null, null), PageRequest.of(0, 50)))
                .thenReturn(List.of(new AlertWithReadState(alert, false)));

        List<AlertResponse> results = service.listAlerts(EMAIL, 0, 50);

        assertThat(results).hasSize(1);
        AlertResponse first = results.get(0);
        assertThat(first.id()).isEqualTo(10L);
        assertThat(first.category()).isEqualTo(AlertCategory.INVENTORY);
        assertThat(first.severity()).isEqualTo(AlertSeverity.WARNING);
        assertThat(first.title()).isEqualTo("Low stock: Flour");
        assertThat(first.message()).isEqualTo("Flour is at 3 kg (min: 5 kg).");
        assertThat(first.referenceType()).isEqualTo("INVENTORY_ITEM");
        assertThat(first.referenceId()).isEqualTo(42L);
        assertThat(first.createdAt()).isEqualTo(CREATED_AT);
        assertThat(first.read()).isFalse();
    }

    /** Checks that negative page numbers or sizes outside 1..100 fail with 400 Bad Request. */
    @ParameterizedTest
    @CsvSource({"-1, 20", "0, 0", "0, 101"})
    void listAlertsRejectsOutOfRangePagination(int page, int size) {
        givenActiveMember();

        assertThatThrownBy(() -> service.listAlerts(EMAIL, page, size))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    /** Checks that an inverted date range (from > to) is rejected with 400 Bad Request. */
    @Test
    void listAlertsRejectsInvertedDateRange() {
        givenActiveMember();
        AlertFilter badRange = new AlertFilter(
                null, LocalDate.of(2026, 11, 22), LocalDate.of(2026, 11, 10), null, null);

        assertThatThrownBy(() -> service.listAlerts(EMAIL, 0, 50, badRange))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    /** Checks that getUnreadCount returns the repository's unread count for the current user. */
    @Test
    void getUnreadCountReturnsUnreadTotalForUser() {
        givenActiveMember();
        when(alertRepository.countUnreadByBusinessIdAndUserId(BUSINESS_ID, USER_ID)).thenReturn(4L);

        UnreadAlertCountResponse response = service.getUnreadCount(EMAIL);

        assertThat(response.unreadCount()).isEqualTo(4L);
    }

    /** Checks that marking an unread alert as read saves a read receipt for this user. */
    @Test
    void markAsReadCreatesReceiptForUnreadAlertInUsersBusiness() {
        givenActiveMember();
        Alert alert = sampleAlert(10L, AlertCategory.COMPLIANCE, AlertSeverity.CRITICAL,
                "Audit finding", "Fix required.");
        when(alertRepository.findByIdAndBusinessId(10L, BUSINESS_ID)).thenReturn(Optional.of(alert));
        when(alertReadRepository.existsById(new AlertReadId(10L, USER_ID))).thenReturn(false);

        service.markAsRead(EMAIL, 10L);

        ArgumentCaptor<AlertRead> captor = ArgumentCaptor.forClass(AlertRead.class);
        verify(alertReadRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(new AlertReadId(10L, USER_ID));
    }

    /** Checks that marking an already-read alert again does not insert a duplicate row. */
    @Test
    void markAsReadIsIdempotentWhenAlreadyRead() {
        givenActiveMember();
        Alert alert = sampleAlert(10L, AlertCategory.INVENTORY, AlertSeverity.WARNING,
                "Low stock", "Below min level.");
        when(alertRepository.findByIdAndBusinessId(10L, BUSINESS_ID)).thenReturn(Optional.of(alert));
        when(alertReadRepository.existsById(new AlertReadId(10L, USER_ID))).thenReturn(true);

        service.markAsRead(EMAIL, 10L);

        verify(alertReadRepository, never()).save(any());
    }

    /** Checks that trying to mark a missing or another business's alert returns 404 Not Found. */
    @Test
    void markAsReadThrowsNotFoundWhenAlertIsMissingOrBelongsToAnotherBusiness() {
        givenActiveMember();
        when(alertRepository.findByIdAndBusinessId(99L, BUSINESS_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markAsRead(EMAIL, 99L))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    /** Checks that markAllAsRead creates a read receipt for every unread alert in one batch. */
    @Test
    void markAllAsReadBatchSavesReceiptsForAllUnreadAlerts() {
        givenActiveMember();
        when(alertRepository.findUnreadAlertIdsByBusinessIdAndUserId(BUSINESS_ID, USER_ID))
                .thenReturn(List.of(10L, 11L));

        service.markAllAsRead(EMAIL);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AlertRead>> captor = ArgumentCaptor.forClass(List.class);
        verify(alertReadRepository).saveAll(captor.capture());
        assertThat(captor.getValue())
                .extracting(AlertRead::getId)
                .containsExactly(new AlertReadId(10L, USER_ID), new AlertReadId(11L, USER_ID));
    }

    /** Checks that markAllAsRead skips saving anything when the user has no unread alerts. */
    @Test
    void markAllAsReadSkipsDatabaseWriteWhenNothingIsUnread() {
        givenActiveMember();
        when(alertRepository.findUnreadAlertIdsByBusinessIdAndUserId(BUSINESS_ID, USER_ID))
                .thenReturn(List.of());

        service.markAllAsRead(EMAIL);

        verify(alertReadRepository, never()).saveAll(any());
    }

    /** Checks that createAlert trims extra spaces and returns the new alert as unread. */
    @Test
    void createAlertSavesTrimmedBusinessScopedAlert() {
        when(alertRepository.save(any())).thenAnswer(invocation -> {
            Alert saved = invocation.getArgument(0);
            saved.setId(55L);
            saved.setCreatedAt(Timestamp.from(CREATED_AT));
            return saved;
        });

        AlertResponse created = service.createAlert(new AlertDraft(
                BUSINESS_ID,
                AlertCategory.INVENTORY,
                AlertSeverity.WARNING,
                "  Low stock: Flour  ",
                "  Flour is below minimum level.  ",
                "INVENTORY_ITEM",
                42L));

        assertThat(created.id()).isEqualTo(55L);
        assertThat(created.title()).isEqualTo("Low stock: Flour");
        assertThat(created.message()).isEqualTo("Flour is below minimum level.");
        assertThat(created.read()).isFalse();
    }

    /** Checks that a missing or blank email is rejected with 401 Unauthorized. */
    @Test
    void rejectsBlankEmailWithUnauthorized() {
        assertThatThrownBy(() -> service.getUnreadCount(" "))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    /** Checks that a user who does not belong to any business is rejected with 403 Forbidden. */
    @Test
    void rejectsUserWithoutBusinessMembershipWithForbidden() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(null);

        assertThatThrownBy(() -> service.getUnreadCount(EMAIL))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    /** Sets up the mocked auth repository so EMAIL resolves to an active user in BUSINESS_ID. */
    private void givenActiveMember() {
        when(authRepository.findBusinessIdByUserEmail(EMAIL)).thenReturn(BUSINESS_ID);
        User user = new User();
        user.setId(USER_ID);
        user.setEmail(EMAIL);
        when(authRepository.findUserByEmailAndEnabled(EMAIL, true)).thenReturn(Optional.of(user));
    }

    /** Builds a sample Alert entity for test assertions. */
    private Alert sampleAlert(Long id, AlertCategory category, AlertSeverity severity, String title, String message) {
        Alert alert = new Alert();
        alert.setId(id);
        alert.setBusinessId(BUSINESS_ID);
        alert.setCategory(category);
        alert.setSeverity(severity);
        alert.setTitle(title);
        alert.setMessage(message);
        alert.setReferenceType("INVENTORY_ITEM");
        alert.setReferenceId(42L);
        alert.setCreatedAt(Timestamp.from(CREATED_AT));
        return alert;
    }
}
