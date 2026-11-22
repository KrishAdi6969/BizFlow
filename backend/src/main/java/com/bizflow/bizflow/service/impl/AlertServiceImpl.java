package com.bizflow.bizflow.service.impl;

import com.bizflow.bizflow.dto.AlertResponse;
import com.bizflow.bizflow.dto.UnreadAlertCountResponse;
import com.bizflow.bizflow.entity.Alert;
import com.bizflow.bizflow.entity.AlertRead;
import com.bizflow.bizflow.entity.AlertReadId;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;
import com.bizflow.bizflow.repository.AlertReadRepository;
import com.bizflow.bizflow.repository.AlertRepository;
import com.bizflow.bizflow.repository.AuthRepository;
import com.bizflow.bizflow.service.AlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Handles fetching, counting, creating, and dismissing alerts for a business. */
@Service
@RequiredArgsConstructor
public class AlertServiceImpl implements AlertService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AlertRepository alertRepository;
    private final AlertReadRepository alertReadRepository;
    private final AuthRepository authRepository;

    /** Lists alerts for the user's business from newest to oldest, with each alert's read status. */
    @Override
    @Transactional(readOnly = true)
    public List<AlertResponse> listAlerts(String email, int page, int size) {
        AuthenticatedMember member = requireMember(email);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Page must be 0 or more and size between 1 and " + MAX_PAGE_SIZE + ".");
        }
        return alertRepository
                .findWithReadStateByBusinessId(member.businessId(), member.userId(), PageRequest.of(page, size))
                .stream()
                .map(AlertResponse::from)
                .toList();
    }

    /** Counts how many alerts in the user's business have not been read by this user yet. */
    @Override
    @Transactional(readOnly = true)
    public UnreadAlertCountResponse getUnreadCount(String email) {
        AuthenticatedMember member = requireMember(email);
        long count = alertRepository.countUnreadByBusinessIdAndUserId(member.businessId(), member.userId());
        return new UnreadAlertCountResponse(count);
    }

    /** Marks one alert as read for this user; safe to call again if already read. */
    @Override
    @Transactional
    public void markAsRead(String email, Long alertId) {
        AuthenticatedMember member = requireMember(email);
        // Make sure the alert exists and belongs to the user's own business
        alertRepository.findByIdAndBusinessId(alertId, member.businessId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert not found."));

        AlertReadId receiptId = new AlertReadId(alertId, member.userId());
        if (!alertReadRepository.existsById(receiptId)) {
            alertReadRepository.save(AlertRead.of(alertId, member.userId()));
        }
    }

    /** Marks all unread alerts in the user's business as read for this user. */
    @Override
    @Transactional
    public void markAllAsRead(String email) {
        AuthenticatedMember member = requireMember(email);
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
    @Override
    @Transactional
    public AlertResponse createAlert(
            Long businessId,
            AlertCategory category,
            AlertSeverity severity,
            String title,
            String message,
            String referenceType,
            Long referenceId) {
        Alert alert = new Alert();
        alert.setBusinessId(businessId);
        alert.setCategory(category);
        alert.setSeverity(severity);
        alert.setTitle(title.trim());
        alert.setMessage(message.trim());
        alert.setReferenceType(referenceType);
        alert.setReferenceId(referenceId);
        return AlertResponse.from(alertRepository.save(alert), false);
    }

    /** Checks that the caller is an active user belonging to a business and returns both IDs. */
    private AuthenticatedMember requireMember(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }
        Long businessId = authRepository.findBusinessIdByUserEmail(email);
        if (businessId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No business membership was found.");
        }
        Long userId = authRepository.findUserByEmailAndEnabled(email, true)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found."))
                .getId();
        return new AuthenticatedMember(businessId, userId);
    }

    private record AuthenticatedMember(Long businessId, Long userId) {
    }
}
