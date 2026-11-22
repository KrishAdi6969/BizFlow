package com.bizflow.bizflow.service;

import com.bizflow.bizflow.dto.AlertResponse;
import com.bizflow.bizflow.dto.UnreadAlertCountResponse;
import com.bizflow.bizflow.enums.AlertCategory;
import com.bizflow.bizflow.enums.AlertSeverity;

import java.util.List;

/** Manages business alerts and tracks which alerts each user has read. */
public interface AlertService {

    /** Returns a page of alerts for the user's business, newest first. */
    List<AlertResponse> listAlerts(String email, int page, int size);

    /** Returns how many unread alerts the user currently has. */
    UnreadAlertCountResponse getUnreadCount(String email);

    /** Marks a single alert as read for the given user. */
    void markAsRead(String email, Long alertId);

    /** Marks every unread alert in the user's business as read for the given user. */
    void markAllAsRead(String email);

    /** Creates and saves a new alert for a business so its users are notified. */
    AlertResponse createAlert(
            Long businessId,
            AlertCategory category,
            AlertSeverity severity,
            String title,
            String message,
            String referenceType,
            Long referenceId);
}
