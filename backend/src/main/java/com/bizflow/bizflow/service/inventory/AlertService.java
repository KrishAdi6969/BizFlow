package com.bizflow.bizflow.service.inventory;

import com.bizflow.bizflow.dto.AlertDraft;
import com.bizflow.bizflow.dto.AlertFilter;
import com.bizflow.bizflow.dto.AlertResponse;
import com.bizflow.bizflow.dto.UnreadAlertCountResponse;
import com.bizflow.bizflow.entity.Alert;
import com.bizflow.bizflow.entity.AlertRead;
import com.bizflow.bizflow.entity.AlertReadId;
import com.bizflow.bizflow.repository.AlertReadRepository;
import com.bizflow.bizflow.repository.AlertRepository;
import com.bizflow.bizflow.repository.AlertRepository.ReadCriteria;
import com.bizflow.bizflow.service.BusinessMembershipService;
import com.bizflow.bizflow.service.BusinessMembershipService.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/** Handles fetching, counting, creating, and dismissing alerts for a business. */
@Service("alertServiceImpl")
@RequiredArgsConstructor
public class AlertService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AlertRepository alertRepository;
    private final AlertReadRepository alertReadRepository;
    private final BusinessMembershipService membershipService;

    /** Lists alerts for the user's business from newest to oldest, with each alert's read status. */
    @Transactional(readOnly = true)
    public List<AlertResponse> listAlerts(String email, int page, int size) {
        return listAlerts(email, page, size, AlertFilter.none());
    }

    /** Lists alerts matching optional date, category, and product-type filters, newest first. */
    @Transactional(readOnly = true)
    public List<AlertResponse> listAlerts(String email, int page, int size, AlertFilter filter) {
        Member member = membershipService.requireMember(email);
        boolean invalidSize = size < 1 || size > MAX_PAGE_SIZE;
        if (page < 0 || invalidSize) {
            String message = "Page must be 0 or more and size between 1 and " + MAX_PAGE_SIZE + ".";
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }

        AlertFilter effective = filter == null ? AlertFilter.none() : filter;
        if (isReversedRange(effective.from(), effective.to())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Start date cannot be after end date.");
        }

        // Prefer an explicit Instant cutoff (used by the 7-day homepage drawer) over a calendar date.
        Timestamp fromTs = effective.since() == null
                ? startOfDay(effective.from()) : Timestamp.from(effective.since());
        // Exclusive upper bound includes the entire 'to' calendar day up to 23:59:59.999 UTC.
        Timestamp toExclusiveTs = effective.to() == null ? null : startOfDay(effective.to().plusDays(1));

        var pageRequest = PageRequest.of(page, size);
        Long businessId = member.businessId();
        Long userId = member.userId();
        var category = effective.category();
        Long inventoryCategoryId = effective.inventoryCategoryId();
        var criteria = new ReadCriteria(businessId, userId, fromTs, toExclusiveTs, category, inventoryCategoryId);
        var alerts = alertRepository.findFilteredWithReadState(criteria, pageRequest);
        return alerts.stream().map(AlertResponse::from).toList();
    }

    private static boolean isReversedRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            return false;
        }
        return from.isAfter(to);
    }

    private static Timestamp startOfDay(LocalDate date) {
        return date == null ? null : Timestamp.from(date.atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    /** Counts how many alerts in the user's business have not been read by this user yet. */
    @Transactional(readOnly = true)
    public UnreadAlertCountResponse getUnreadCount(String email) {
        Member member = membershipService.requireMember(email);
        long count = alertRepository.countUnreadByBusinessIdAndUserId(member.businessId(), member.userId());
        return new UnreadAlertCountResponse(count);
    }

    /** Marks one alert as read for this user; safe to call again if already read. */
    @Transactional
    public void markAsRead(String email, Long alertId) {
        Member member = membershipService.requireMember(email);
        // Make sure the alert exists and belongs to the user's own business
        var matchingAlert = alertRepository.findByIdAndBusinessId(alertId, member.businessId());
        if (matchingAlert.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert not found.");
        }

        AlertReadId receiptId = new AlertReadId(alertId, member.userId());
        if (!alertReadRepository.existsById(receiptId)) {
            alertReadRepository.save(AlertRead.of(alertId, member.userId()));
        }
    }

    /** Marks all unread alerts in the user's business as read for this user. */
    @Transactional
    public void markAllAsRead(String email) {
        Member member = membershipService.requireMember(email);
        List<Long> unreadIds = alertRepository
                .findUnreadAlertIdsByBusinessIdAndUserId(member.businessId(), member.userId());
        if (unreadIds.isEmpty()) {
            return;
        }
        List<AlertRead> receipts = unreadIds.stream()
                .map(alertId -> AlertRead.of(alertId, member.userId()))
                .toList();
        alertReadRepository.saveAll(receipts);
    }

    /** Saves a new alert for a business (starts unread for all users in that business). */
    @Transactional
    public AlertResponse createAlert(AlertDraft draft) {
        Alert alert = new Alert();
        alert.setBusinessId(draft.businessId());
        alert.setCategory(draft.category());
        alert.setSeverity(draft.severity());
        alert.setTitle(draft.title().trim());
        alert.setMessage(draft.message().trim());
        alert.setReferenceType(draft.referenceType());
        alert.setReferenceId(draft.referenceId());
        return AlertResponse.from(alertRepository.save(alert), false);
    }
}
