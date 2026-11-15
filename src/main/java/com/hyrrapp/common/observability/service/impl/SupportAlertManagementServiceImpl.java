package com.hyrrapp.common.observability.service.impl;

import com.hyrrapp.common.observability.dto.*;
import com.hyrrapp.common.observability.entity.SupportAlertLifecycleEventEntity;
import com.hyrrapp.common.observability.entity.SupportAlertOccurrenceEntity;
import com.hyrrapp.common.observability.entity.SupportAlertRuleEntity;
import com.hyrrapp.common.observability.repository.SupportAlertLifecycleEventRepository;
import com.hyrrapp.common.observability.repository.SupportAlertOccurrenceRepository;
import com.hyrrapp.common.observability.repository.SupportAlertRuleRepository;
import com.hyrrapp.common.observability.service.SupportAlertManagementService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportAlertManagementServiceImpl implements SupportAlertManagementService {

    private final SupportAlertRuleRepository ruleRepository;
    private final SupportAlertOccurrenceRepository occurrenceRepository;
    private final SupportAlertLifecycleEventRepository lifecycleEventRepository;
    private final ObjectProvider<NotificationService> notificationServiceProvider;

    @Override
    @Transactional(readOnly = true)
    public List<AlertRuleDto> getAllRules() {
        return ruleRepository.findAll().stream()
                .map(this::mapRuleToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AlertRuleDto getRule(String ruleId) {
        SupportAlertRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new NoSuchElementException("Alert rule not found: " + ruleId));
        return mapRuleToDto(entity);
    }

    @Override
    @Transactional
    public AlertRuleDto createRule(CreateAlertRuleRequest request, String actor) {
        if (ruleRepository.findByRuleId(request.getRuleId()).isPresent()) {
            throw new IllegalArgumentException("Rule with ID already exists: " + request.getRuleId());
        }

        SupportAlertRuleEntity entity = SupportAlertRuleEntity.builder()
                .ruleId(request.getRuleId())
                .ruleName(request.getRuleName())
                .description(request.getDescription())
                .serviceId(request.getServiceId())
                .metricName(request.getMetricName())
                .operator(request.getOperator() != null ? request.getOperator() : ">")
                .threshold(request.getThreshold())
                .evaluationWindowSeconds(request.getEvaluationWindowSeconds() != null ? request.getEvaluationWindowSeconds() : 120)
                .consecutiveFailuresRequired(request.getConsecutiveFailuresRequired() != null ? request.getConsecutiveFailuresRequired() : 1)
                .severity(request.getSeverity() != null ? request.getSeverity() : "SEV_2_MAJOR")
                .enabled(request.getEnabled() != null ? request.getEnabled() : true)
                .runbookUrl(request.getRunbookUrl())
                .createdBy(actor != null ? actor : "system")
                .updatedBy(actor != null ? actor : "system")
                .build();

        return mapRuleToDto(ruleRepository.save(entity));
    }

    @Override
    @Transactional
    public AlertRuleDto updateRule(String ruleId, UpdateAlertRuleRequest request, String actor) {
        SupportAlertRuleEntity entity = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new NoSuchElementException("Alert rule not found: " + ruleId));

        if (request.getRuleName() != null) entity.setRuleName(request.getRuleName());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getOperator() != null) entity.setOperator(request.getOperator());
        if (request.getThreshold() != null) entity.setThreshold(request.getThreshold());
        if (request.getEvaluationWindowSeconds() != null) entity.setEvaluationWindowSeconds(request.getEvaluationWindowSeconds());
        if (request.getConsecutiveFailuresRequired() != null) entity.setConsecutiveFailuresRequired(request.getConsecutiveFailuresRequired());
        if (request.getSeverity() != null) entity.setSeverity(request.getSeverity());
        if (request.getEnabled() != null) entity.setEnabled(request.getEnabled());
        if (request.getRunbookUrl() != null) entity.setRunbookUrl(request.getRunbookUrl());
        entity.setUpdatedBy(actor != null ? actor : "system");

        return mapRuleToDto(ruleRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlertOccurrenceDto> getAlertOccurrences(String status, String severity) {
        List<SupportAlertOccurrenceEntity> occurrences;
        if (status != null && !status.isBlank() && severity != null && !severity.isBlank()) {
            occurrences = occurrenceRepository.findByStatus(status).stream()
                    .filter(a -> severity.equalsIgnoreCase(a.getSeverity()))
                    .collect(Collectors.toList());
        } else if (status != null && !status.isBlank()) {
            occurrences = occurrenceRepository.findByStatus(status);
        } else if (severity != null && !severity.isBlank()) {
            occurrences = occurrenceRepository.findBySeverity(severity);
        } else {
            occurrences = occurrenceRepository.findAllByOrderByLastTriggeredAtDesc();
        }

        return occurrences.stream()
                .map(this::mapOccurrenceToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AlertOccurrenceDto getAlertOccurrence(String alertId) {
        SupportAlertOccurrenceEntity entity = occurrenceRepository.findByAlertId(alertId)
                .orElseThrow(() -> new NoSuchElementException("Alert occurrence not found: " + alertId));
        return mapOccurrenceToDto(entity);
    }

    @Override
    @Transactional
    public AlertOccurrenceDto acknowledgeAlert(String alertId, String actor, AcknowledgeAlertRequest request) {
        SupportAlertOccurrenceEntity entity = occurrenceRepository.findByAlertId(alertId)
                .orElseThrow(() -> new NoSuchElementException("Alert occurrence not found: " + alertId));

        if ("RESOLVED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Cannot acknowledge an already resolved alert: " + alertId);
        }

        String previousStatus = entity.getStatus();
        OffsetDateTime now = OffsetDateTime.now();
        entity.setStatus("ACKNOWLEDGED");
        entity.setAcknowledgedAt(now);
        entity.setAcknowledgedBy(actor);
        entity.setAcknowledgementNote(request != null ? request.getNote() : "Acknowledged by operator");

        SupportAlertOccurrenceEntity saved = occurrenceRepository.save(entity);

        recordLifecycleEvent(alertId, "ACKNOWLEDGED", previousStatus, "ACKNOWLEDGED", actor,
                request != null ? request.getNote() : "Acknowledged", entity.getCurrentValue());

        return mapOccurrenceToDto(saved);
    }

    @Override
    @Transactional
    public AlertOccurrenceDto resolveAlert(String alertId, String actor, ResolveAlertRequest request) {
        SupportAlertOccurrenceEntity entity = occurrenceRepository.findByAlertId(alertId)
                .orElseThrow(() -> new NoSuchElementException("Alert occurrence not found: " + alertId));

        if ("RESOLVED".equalsIgnoreCase(entity.getStatus())) {
            return mapOccurrenceToDto(entity);
        }

        String previousStatus = entity.getStatus();
        OffsetDateTime now = OffsetDateTime.now();
        entity.setStatus("RESOLVED");
        entity.setResolvedAt(now);
        entity.setResolvedBy(actor);
        entity.setResolutionReason(request != null && request.getReason() != null ? request.getReason() : "Manually resolved by operator");

        SupportAlertOccurrenceEntity saved = occurrenceRepository.save(entity);

        recordLifecycleEvent(alertId, "RESOLVED", previousStatus, "RESOLVED", actor,
                request != null ? request.getReason() : "Resolved", entity.getCurrentValue());

        return mapOccurrenceToDto(saved);
    }

    @Override
    @Transactional
    public AlertOccurrenceDto suppressAlert(String alertId, String actor, String reason) {
        SupportAlertOccurrenceEntity entity = occurrenceRepository.findByAlertId(alertId)
                .orElseThrow(() -> new NoSuchElementException("Alert occurrence not found: " + alertId));

        if ("RESOLVED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Cannot suppress an already resolved alert: " + alertId);
        }

        String previousStatus = entity.getStatus();
        entity.setStatus("SUPPRESSED");
        SupportAlertOccurrenceEntity saved = occurrenceRepository.save(entity);

        recordLifecycleEvent(alertId, "SUPPRESSED", previousStatus, "SUPPRESSED", actor, reason, entity.getCurrentValue());

        return mapOccurrenceToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlertLifecycleEventDto> getAlertLifecycleEvents(String alertId) {
        return lifecycleEventRepository.findByAlertIdOrderByCreatedAtDesc(alertId).stream()
                .map(this::mapEventToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public AlertOccurrenceDto evaluateRule(String ruleId, Double metricValue) {
        SupportAlertRuleEntity rule = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new NoSuchElementException("Alert rule not found: " + ruleId));

        if (Boolean.FALSE.equals(rule.getEnabled())) {
            log.info("Rule {} is disabled, skipping evaluation", ruleId);
            return null;
        }

        boolean breached = evaluateCondition(rule.getOperator(), metricValue, rule.getThreshold());
        String fingerprint = computeFingerprint(rule.getRuleId(), rule.getServiceId(), rule.getMetricName(), "production");

        Optional<SupportAlertOccurrenceEntity> existingOpt = occurrenceRepository.findByFingerprint(fingerprint);
        OffsetDateTime now = OffsetDateTime.now();

        if (breached) {
            SupportAlertOccurrenceEntity occurrence;
            String eventType;
            String prevStatus;

            if (existingOpt.isPresent()) {
                occurrence = existingOpt.get();
                prevStatus = occurrence.getStatus();
                if ("RESOLVED".equalsIgnoreCase(occurrence.getStatus()) || "SUPPRESSED".equalsIgnoreCase(occurrence.getStatus())) {
                    // New firing incident for previously resolved alert
                    occurrence.setAlertId("ALT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
                    occurrence.setStatus("FIRING");
                    occurrence.setCurrentValue(metricValue);
                    occurrence.setThresholdValue(rule.getThreshold());
                    occurrence.setOccurrenceCount(1);
                    occurrence.setFirstTriggeredAt(now);
                    occurrence.setLastTriggeredAt(now);
                    occurrence.setAcknowledgedAt(null);
                    occurrence.setAcknowledgedBy(null);
                    occurrence.setAcknowledgementNote(null);
                    occurrence.setResolvedAt(null);
                    occurrence.setResolvedBy(null);
                    occurrence.setResolutionReason(null);
                    eventType = "TRIGGERED";
                } else {
                    // Deduplication: Increment count on active incident (INV-MON-03, INV-MON-04)
                    occurrence.setCurrentValue(metricValue);
                    occurrence.setOccurrenceCount(occurrence.getOccurrenceCount() + 1);
                    occurrence.setLastTriggeredAt(now);
                    eventType = "RETRIGGERED";
                }
            } else {
                occurrence = SupportAlertOccurrenceEntity.builder()
                        .alertId("ALT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .ruleId(rule.getRuleId())
                        .fingerprint(fingerprint)
                        .serviceId(rule.getServiceId())
                        .metricName(rule.getMetricName())
                        .severity(rule.getSeverity())
                        .status("FIRING")
                        .currentValue(metricValue)
                        .thresholdValue(rule.getThreshold())
                        .summary(String.format("Service %s breached metric %s: current=%.2f %s threshold=%.2f",
                                rule.getServiceId(), rule.getMetricName(), metricValue, rule.getOperator(), rule.getThreshold()))
                        .occurrenceCount(1)
                        .firstTriggeredAt(now)
                        .lastTriggeredAt(now)
                        .build();
                prevStatus = "NONE";
                eventType = "TRIGGERED";
            }

            SupportAlertOccurrenceEntity saved = occurrenceRepository.save(occurrence);
            recordLifecycleEvent(saved.getAlertId(), eventType, prevStatus, saved.getStatus(), "SYSTEM",
                    "Breach detected: " + metricValue, metricValue);

            // INV-MON-08: Dispatch notification idempotently
            dispatchNotificationSafely(saved);

            return mapOccurrenceToDto(saved);
        } else {
            // INV-MON-05: Automated recovery state synchronization
            if (existingOpt.isPresent()) {
                SupportAlertOccurrenceEntity occurrence = existingOpt.get();
                if ("FIRING".equalsIgnoreCase(occurrence.getStatus()) || "ACKNOWLEDGED".equalsIgnoreCase(occurrence.getStatus())) {
                    String prevStatus = occurrence.getStatus();
                    occurrence.setStatus("RESOLVED");
                    occurrence.setResolvedAt(now);
                    occurrence.setResolvedBy("SYSTEM_AUTO_RECOVERY");
                    occurrence.setResolutionReason(String.format("Metric normalized: value=%.2f (threshold=%.2f)",
                            metricValue, rule.getThreshold()));
                    occurrence.setCurrentValue(metricValue);

                    SupportAlertOccurrenceEntity saved = occurrenceRepository.save(occurrence);
                    recordLifecycleEvent(saved.getAlertId(), "AUTO_RESOLVED", prevStatus, "RESOLVED", "SYSTEM",
                            "Auto-recovered to value: " + metricValue, metricValue);

                    log.info("Alert {} automatically resolved due to metric normalization", saved.getAlertId());
                    return mapOccurrenceToDto(saved);
                }
            }
            return null;
        }
    }

    private boolean evaluateCondition(String operator, Double value, Double threshold) {
        if (value == null || threshold == null) return false;
        return switch (operator != null ? operator.trim() : ">") {
            case ">" -> value > threshold;
            case ">=" -> value >= threshold;
            case "<" -> value < threshold;
            case "<=" -> value <= threshold;
            case "==" -> Math.abs(value - threshold) < 0.0001;
            case "!=" -> Math.abs(value - threshold) >= 0.0001;
            default -> value > threshold;
        };
    }

    public static String computeFingerprint(String ruleId, String serviceId, String metricName, String environment) {
        try {
            String input = String.format("%s:%s:%s:%s", ruleId, serviceId, metricName, environment);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 digest algorithm not available", e);
        }
    }

    private void recordLifecycleEvent(String alertId, String eventType, String previousStatus, String newStatus,
                                     String actor, String note, Double metricValue) {
        try {
            SupportAlertLifecycleEventEntity event = SupportAlertLifecycleEventEntity.builder()
                    .alertId(alertId)
                    .eventType(eventType)
                    .previousStatus(previousStatus)
                    .newStatus(newStatus)
                    .actor(actor != null ? actor : "system")
                    .note(note)
                    .metricValue(metricValue)
                    .build();
            lifecycleEventRepository.save(event);
        } catch (Exception e) {
            log.warn("Failed to record alert lifecycle event for alert {}: {}", alertId, e.getMessage());
        }
    }

    private void dispatchNotificationSafely(SupportAlertOccurrenceEntity occurrence) {
        try {
            NotificationService notificationService = notificationServiceProvider != null
                    ? notificationServiceProvider.getIfAvailable()
                    : null;
            if (notificationService != null) {
                String idempotencyKey = String.format("ALERT:%s:%s:%d",
                        occurrence.getAlertId(), occurrence.getStatus(), occurrence.getOccurrenceCount());

                CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                        .userId(1L)
                        .type(NotificationType.GENERAL)
                        .title(String.format("Alert [%s]: %s", occurrence.getSeverity(), occurrence.getRuleId()))
                        .message(occurrence.getSummary() != null ? occurrence.getSummary() : "Operational alert triggered")
                        .idempotencyKey(idempotencyKey)
                        .build();

                notificationService.createNotification(cmd);
                log.info("Dispatched alert notification with idempotencyKey={}", idempotencyKey);
            }
        } catch (Exception e) {
            log.warn("Failed to dispatch alert notification (non-fatal): {}", e.getMessage());
        }
    }

    private AlertRuleDto mapRuleToDto(SupportAlertRuleEntity entity) {
        return AlertRuleDto.builder()
                .ruleId(entity.getRuleId())
                .ruleName(entity.getRuleName())
                .description(entity.getDescription())
                .serviceId(entity.getServiceId())
                .metricName(entity.getMetricName())
                .operator(entity.getOperator())
                .threshold(entity.getThreshold())
                .evaluationWindowSeconds(entity.getEvaluationWindowSeconds())
                .consecutiveFailuresRequired(entity.getConsecutiveFailuresRequired())
                .severity(entity.getSeverity())
                .enabled(entity.getEnabled())
                .runbookUrl(entity.getRunbookUrl())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private AlertOccurrenceDto mapOccurrenceToDto(SupportAlertOccurrenceEntity entity) {
        return AlertOccurrenceDto.builder()
                .alertId(entity.getAlertId())
                .ruleId(entity.getRuleId())
                .fingerprint(entity.getFingerprint())
                .serviceId(entity.getServiceId())
                .metricName(entity.getMetricName())
                .severity(entity.getSeverity())
                .status(entity.getStatus())
                .currentValue(entity.getCurrentValue())
                .thresholdValue(entity.getThresholdValue())
                .summary(entity.getSummary())
                .occurrenceCount(entity.getOccurrenceCount())
                .firstTriggeredAt(entity.getFirstTriggeredAt())
                .lastTriggeredAt(entity.getLastTriggeredAt())
                .acknowledgedAt(entity.getAcknowledgedAt())
                .acknowledgedBy(entity.getAcknowledgedBy())
                .acknowledgementNote(entity.getAcknowledgementNote())
                .resolvedAt(entity.getResolvedAt())
                .resolvedBy(entity.getResolvedBy())
                .resolutionReason(entity.getResolutionReason())
                .build();
    }

    private AlertLifecycleEventDto mapEventToDto(SupportAlertLifecycleEventEntity entity) {
        return AlertLifecycleEventDto.builder()
                .id(entity.getId())
                .alertId(entity.getAlertId())
                .eventType(entity.getEventType())
                .previousStatus(entity.getPreviousStatus())
                .newStatus(entity.getNewStatus())
                .actor(entity.getActor())
                .note(entity.getNote())
                .metricValue(entity.getMetricValue())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

