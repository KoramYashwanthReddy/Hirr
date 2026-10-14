package com.hyrrapp.modules.integration.alerts.dto;

import com.hyrrapp.modules.integration.alerts.model.AlertNotificationStatus;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AlertNotificationLogDto(
        Long id,
        Long incidentId,
        Long userId,
        NotificationChannel channel,
        String recipient,
        AlertNotificationStatus status,
        String subject,
        String errorMessage,
        LocalDateTime sentAt
) {}
