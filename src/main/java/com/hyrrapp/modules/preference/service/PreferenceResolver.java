package com.hyrrapp.modules.preference.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.preference.dto.PreferenceDecision;

import java.time.Instant;

public interface PreferenceResolver {

    boolean isNotificationAllowed(User user, NotificationType type);

    boolean isNotificationAllowed(Long userId, NotificationType type);

    boolean isEmailAllowed(User user, String category);

    boolean isEmailAllowed(Long userId, String category);

    boolean isRealtimeAllowed(User user);

    boolean isRealtimeAllowed(Long userId);

    boolean isCalendarSyncAllowed(User user);

    boolean isCalendarSyncAllowed(Long userId);

    boolean isWithinQuietHours(User user, Instant now);

    boolean isWithinQuietHours(Long userId, Instant now);

    PreferenceDecision evaluateNotification(Long userId, NotificationType type, Instant now);

    PreferenceDecision evaluateEmail(Long userId, String category, Instant now);
}
