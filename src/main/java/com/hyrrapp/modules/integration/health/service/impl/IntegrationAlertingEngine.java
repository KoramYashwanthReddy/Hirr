package com.hyrrapp.modules.integration.health.service.impl;

import com.hyrrapp.modules.integration.health.dto.IntegrationHealthAlertDto;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import com.hyrrapp.modules.integration.health.model.HealthComponentType;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory deduplicated alerting engine for integration health.
 * Prevents alert storms via cooldown windows and tracks active, acknowledged,
 * and resolved alert lifecycles per user tenant.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class IntegrationAlertingEngine {

    private static final long COOLDOWN_MINUTES = 15;

    private final NotificationService notificationService;

    // Map: userId -> (alertKey -> AlertRecord)
    private final Map<Long, Map<String, AlertRecord>> userAlerts = new ConcurrentHashMap<>();

    public synchronized List<IntegrationHealthAlertDto> processAlerts(Long userId, List<IntegrationHealthAlertDto> currentDetections) {
        if (userId == null) {
            return Collections.emptyList();
        }

        Map<String, AlertRecord> registry = userAlerts.computeIfAbsent(userId, k -> new ConcurrentHashMap<>());
        LocalDateTime now = LocalDateTime.now();
        Set<String> detectedKeys = new HashSet<>();

        for (IntegrationHealthAlertDto detection : currentDetections) {
            String key = detection.alertKey();
            detectedKeys.add(key);
            AlertRecord existing = registry.get(key);

            if (existing == null) {
                // Brand new alert
                String alertId = UUID.randomUUID().toString();
                AlertRecord record = new AlertRecord(
                        alertId,
                        key,
                        detection.componentType(),
                        detection.componentId(),
                        detection.componentName(),
                        detection.severity(),
                        AlertStatus.ACTIVE,
                        detection.title(),
                        detection.description(),
                        now,
                        null,
                        null,
                        now
                );
                registry.put(key, record);
                dispatchNotificationSafe(userId, detection.title(), detection.description());
            } else {
                // Existing alert — check if in cooldown or needs re-arming
                if (existing.status == AlertStatus.RESOLVED) {
                    existing.status = AlertStatus.ACTIVE;
                    existing.lastNotifiedAt = now;
                    existing.detectedAt = now;
                    dispatchNotificationSafe(userId, detection.title(), detection.description());
                } else if (ChronoUnit.MINUTES.between(existing.lastNotifiedAt, now) >= COOLDOWN_MINUTES
                        && existing.status == AlertStatus.ACTIVE) {
                    existing.lastNotifiedAt = now;
                    log.info("Alert cooldown expired for user {} alertKey {}. Sustained issue.", userId, key);
                }
            }
        }

        // Auto-resolve alerts that are no longer detected
        for (Map.Entry<String, AlertRecord> entry : registry.entrySet()) {
            if (!detectedKeys.contains(entry.getKey()) && entry.getValue().status != AlertStatus.RESOLVED) {
                entry.getValue().status = AlertStatus.RESOLVED;
                log.info("Alert key {} resolved for user {}", entry.getKey(), userId);
            }
        }

        return registry.values().stream()
                .filter(a -> a.status != AlertStatus.RESOLVED)
                .map(this::toDto)
                .sorted(Comparator.comparing(IntegrationHealthAlertDto::detectedAt).reversed())
                .toList();
    }

    public synchronized Optional<IntegrationHealthAlertDto> acknowledge(Long userId, String alertId, String acknowledgedBy) {
        if (userId == null || alertId == null) {
            return Optional.empty();
        }
        Map<String, AlertRecord> registry = userAlerts.get(userId);
        if (registry == null) {
            return Optional.empty();
        }

        for (AlertRecord record : registry.values()) {
            if (record.alertId.equals(alertId)) {
                record.status = AlertStatus.ACKNOWLEDGED;
                record.acknowledgedAt = LocalDateTime.now();
                record.acknowledgedBy = acknowledgedBy;
                return Optional.of(toDto(record));
            }
        }
        return Optional.empty();
    }

    public List<IntegrationHealthAlertDto> getActiveAlerts(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        Map<String, AlertRecord> registry = userAlerts.get(userId);
        if (registry == null) {
            return Collections.emptyList();
        }
        return registry.values().stream()
                .filter(a -> a.status != AlertStatus.RESOLVED)
                .map(this::toDto)
                .sorted(Comparator.comparing(IntegrationHealthAlertDto::detectedAt).reversed())
                .toList();
    }

    private void dispatchNotificationSafe(Long userId, String title, String description) {
        if (notificationService == null) {
            return;
        }
        try {
            notificationService.createNotification(CreateNotificationCommand.builder()
                    .userId(userId)
                    .type(NotificationType.GENERAL)
                    .title("[Integration Health Alert] " + title)
                    .message(description)
                    .build());
        } catch (Exception e) {
            log.warn("Could not dispatch integration health notification to user {}: {}", userId, e.getMessage());
        }
    }

    private IntegrationHealthAlertDto toDto(AlertRecord r) {
        return IntegrationHealthAlertDto.builder()
                .alertId(r.alertId)
                .alertKey(r.alertKey)
                .componentType(r.componentType)
                .componentId(r.componentId)
                .componentName(r.componentName)
                .severity(r.severity)
                .status(r.status)
                .title(r.title)
                .description(r.description)
                .detectedAt(r.detectedAt)
                .acknowledgedAt(r.acknowledgedAt)
                .acknowledgedBy(r.acknowledgedBy)
                .build();
    }

    private static class AlertRecord {
        String alertId;
        String alertKey;
        HealthComponentType componentType;
        Long componentId;
        String componentName;
        AlertSeverity severity;
        AlertStatus status;
        String title;
        String description;
        LocalDateTime detectedAt;
        LocalDateTime acknowledgedAt;
        String acknowledgedBy;
        LocalDateTime lastNotifiedAt;

        AlertRecord(String alertId, String alertKey, HealthComponentType componentType, Long componentId,
                    String componentName, AlertSeverity severity, AlertStatus status, String title,
                    String description, LocalDateTime detectedAt, LocalDateTime acknowledgedAt,
                    String acknowledgedBy, LocalDateTime lastNotifiedAt) {
            this.alertId = alertId;
            this.alertKey = alertKey;
            this.componentType = componentType;
            this.componentId = componentId;
            this.componentName = componentName;
            this.severity = severity;
            this.status = status;
            this.title = title;
            this.description = description;
            this.detectedAt = detectedAt;
            this.acknowledgedAt = acknowledgedAt;
            this.acknowledgedBy = acknowledgedBy;
            this.lastNotifiedAt = lastNotifiedAt;
        }
    }
}
