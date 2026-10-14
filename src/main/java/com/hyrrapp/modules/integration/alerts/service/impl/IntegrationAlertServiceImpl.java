package com.hyrrapp.modules.integration.alerts.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.dto.*;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertIncident;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertNotificationLog;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertRule;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertIncidentRepository;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertNotificationLogRepository;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertRuleRepository;
import com.hyrrapp.modules.integration.alerts.service.IntegrationAlertService;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationAlertServiceImpl implements IntegrationAlertService {

    private final IntegrationAlertRuleRepository ruleRepository;
    private final IntegrationAlertIncidentRepository incidentRepository;
    private final IntegrationAlertNotificationLogRepository notificationLogRepository;

    @Override
    @Transactional(readOnly = true)
    public AlertSummaryMetricsResponse getSummaryMetrics(UserPrincipal principal) {
        requirePrincipal(principal);
        boolean admin = isSuperAdmin(principal);
        Long userId = admin ? null : principal.getId();

        long activeCount = incidentRepository.countByStatus(admin, userId, AlertStatus.ACTIVE);
        long ackCount = incidentRepository.countByStatus(admin, userId, AlertStatus.ACKNOWLEDGED);
        long criticalCount = incidentRepository.countBySeverityAndStatusIn(admin, userId, AlertSeverity.CRITICAL, List.of(AlertStatus.ACTIVE, AlertStatus.ACKNOWLEDGED));
        long errorCount = incidentRepository.countBySeverityAndStatusIn(admin, userId, AlertSeverity.ERROR, List.of(AlertStatus.ACTIVE, AlertStatus.ACKNOWLEDGED));
        long warningCount = incidentRepository.countBySeverityAndStatusIn(admin, userId, AlertSeverity.WARNING, List.of(AlertStatus.ACTIVE, AlertStatus.ACKNOWLEDGED));
        long resolved24h = incidentRepository.countResolvedSince(admin, userId, LocalDateTime.now().minusHours(24));

        return AlertSummaryMetricsResponse.builder()
                .totalActive(activeCount + ackCount)
                .criticalCount(criticalCount)
                .errorCount(errorCount)
                .warningCount(warningCount)
                .acknowledgedCount(ackCount)
                .resolved24hCount(resolved24h)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AlertIncidentDto> searchIncidents(
            UserPrincipal principal,
            AlertStatus status,
            AlertSeverity severity,
            String componentType,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable
    ) {
        requirePrincipal(principal);
        boolean admin = isSuperAdmin(principal);
        Long userId = admin ? null : principal.getId();

        return incidentRepository.searchIncidents(admin, userId, status, severity, componentType, from, to, pageable)
                .map(this::toIncidentDto);
    }

    @Override
    @Transactional(readOnly = true)
    public AlertIncidentDetailResponse getIncidentDetail(UserPrincipal principal, Long incidentId) {
        requirePrincipal(principal);
        IntegrationAlertIncident incident = findIncidentScoped(principal, incidentId);

        AlertRuleDto ruleDto = null;
        if (incident.getRuleId() != null) {
            ruleDto = ruleRepository.findById(incident.getRuleId()).map(this::toRuleDto).orElse(null);
        }

        List<AlertNotificationLogDto> notifications = notificationLogRepository.findByIncidentIdOrderBySentAtDesc(incidentId)
                .stream()
                .map(this::toLogDto)
                .toList();

        String explorerQuery = incident.getComponentName() != null ? incident.getComponentName() : incident.getComponentType();
        String explorerUrl = "/app/integrations/logs/?query=" + URLEncoder.encode(explorerQuery, StandardCharsets.UTF_8);

        return AlertIncidentDetailResponse.builder()
                .incident(toIncidentDto(incident))
                .rule(ruleDto)
                .notificationHistory(notifications)
                .activityExplorerUrl(explorerUrl)
                .build();
    }

    @Override
    @Transactional
    public AlertIncidentDto acknowledgeAlert(UserPrincipal principal, Long incidentId, AcknowledgeAlertRequest request) {
        requirePrincipal(principal);
        IntegrationAlertIncident incident = findIncidentScoped(principal, incidentId);

        if (incident.getStatus() == AlertStatus.RESOLVED) {
            throw new BadRequestException("Resolved alerts cannot be acknowledged. The incident is already closed.");
        }

        incident.setStatus(AlertStatus.ACKNOWLEDGED);
        incident.setAcknowledgedAt(LocalDateTime.now());
        incident.setAcknowledgedBy(principal.getEmail() != null ? principal.getEmail() : principal.getUsername());
        if (request != null && request.notes() != null && !request.notes().isBlank()) {
            incident.setResolutionNotes((incident.getResolutionNotes() != null ? incident.getResolutionNotes() + " | " : "") + "Ack Notes: " + request.notes());
        }

        return toIncidentDto(incidentRepository.save(incident));
    }

    @Override
    @Transactional
    public AlertIncidentDto resolveAlert(UserPrincipal principal, Long incidentId, ResolveAlertRequest request) {
        requirePrincipal(principal);
        IntegrationAlertIncident incident = findIncidentScoped(principal, incidentId);

        if (incident.getStatus() == AlertStatus.RESOLVED) {
            return toIncidentDto(incident); // Idempotent
        }

        incident.setStatus(AlertStatus.RESOLVED);
        incident.setResolvedAt(LocalDateTime.now());
        incident.setResolvedBy(principal.getEmail() != null ? principal.getEmail() : principal.getUsername());
        if (request != null && request.resolutionNotes() != null) {
            incident.setResolutionNotes(request.resolutionNotes());
        }

        return toIncidentDto(incidentRepository.save(incident));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AlertRuleDto> getRules(UserPrincipal principal) {
        requirePrincipal(principal);
        List<IntegrationAlertRule> rules = isSuperAdmin(principal)
                ? ruleRepository.findAll()
                : ruleRepository.findAccessibleRules(principal.getId());

        return rules.stream().map(this::toRuleDto).toList();
    }

    @Override
    @Transactional
    public AlertRuleDto createRule(UserPrincipal principal, CreateAlertRuleRequest request) {
        requirePrincipal(principal);
        if (ruleRepository.existsByRuleNameAndUserId(request.ruleName(), principal.getId())) {
            throw new BadRequestException("An alert rule with the name '" + request.ruleName() + "' already exists.");
        }

        IntegrationAlertRule rule = IntegrationAlertRule.builder()
                .userId(principal.getId())
                .ruleName(request.ruleName())
                .conditionType(request.conditionType())
                .severity(request.severity())
                .thresholdValue(request.thresholdValue())
                .windowMinutes(request.windowMinutes() != null ? request.windowMinutes() : 60)
                .cooldownMinutes(request.cooldownMinutes() != null ? request.cooldownMinutes() : 15)
                .notificationChannel(request.notificationChannel() != null ? request.notificationChannel() : NotificationChannel.IN_APP)
                .enabled(request.enabled() != null ? request.enabled() : true)
                .build();

        return toRuleDto(ruleRepository.save(rule));
    }

    @Override
    @Transactional
    public AlertRuleDto updateRule(UserPrincipal principal, Long ruleId, UpdateAlertRuleRequest request) {
        requirePrincipal(principal);
        IntegrationAlertRule rule = findRuleScoped(principal, ruleId);

        if (request.ruleName() != null && !request.ruleName().isBlank()) {
            rule.setRuleName(request.ruleName());
        }
        if (request.conditionType() != null) {
            rule.setConditionType(request.conditionType());
        }
        if (request.severity() != null) {
            rule.setSeverity(request.severity());
        }
        if (request.thresholdValue() != null) {
            rule.setThresholdValue(request.thresholdValue());
        }
        if (request.windowMinutes() != null) {
            rule.setWindowMinutes(request.windowMinutes());
        }
        if (request.cooldownMinutes() != null) {
            rule.setCooldownMinutes(request.cooldownMinutes());
        }
        if (request.notificationChannel() != null) {
            rule.setNotificationChannel(request.notificationChannel());
        }
        if (request.enabled() != null) {
            rule.setEnabled(request.enabled());
        }

        return toRuleDto(ruleRepository.save(rule));
    }

    @Override
    @Transactional
    public AlertRuleDto toggleRule(UserPrincipal principal, Long ruleId) {
        requirePrincipal(principal);
        IntegrationAlertRule rule = findRuleScoped(principal, ruleId);
        rule.setEnabled(!Boolean.TRUE.equals(rule.getEnabled()));
        return toRuleDto(ruleRepository.save(rule));
    }

    @Override
    @Transactional
    public void deleteRule(UserPrincipal principal, Long ruleId) {
        requirePrincipal(principal);
        IntegrationAlertRule rule = findRuleScoped(principal, ruleId);
        ruleRepository.delete(rule);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AlertNotificationLogDto> getNotificationLogs(UserPrincipal principal, Pageable pageable) {
        requirePrincipal(principal);
        return notificationLogRepository.findByUserIdOrderBySentAtDesc(principal.getId(), pageable)
                .map(this::toLogDto);
    }

    private IntegrationAlertIncident findIncidentScoped(UserPrincipal principal, Long incidentId) {
        IntegrationAlertIncident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert incident not found: " + incidentId));

        if (!isSuperAdmin(principal)) {
            if (incident.getUserId() != null && !incident.getUserId().equals(principal.getId())) {
                throw new ResourceNotFoundException("Alert incident not found: " + incidentId);
            }
        }
        return incident;
    }

    private IntegrationAlertRule findRuleScoped(UserPrincipal principal, Long ruleId) {
        IntegrationAlertRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert rule not found: " + ruleId));

        if (!isSuperAdmin(principal)) {
            if (rule.getUserId() != null && !rule.getUserId().equals(principal.getId())) {
                throw new AccessDeniedException("You are not authorized to modify this alert rule.");
            }
        }
        return rule;
    }

    private void requirePrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authenticated user required for alert management.");
        }
    }

    private boolean isSuperAdmin(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) {
            return false;
        }
        return principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority())
                        || "ROLE_ADMIN".equals(a.getAuthority())
                        || "SUPER_ADMIN".equals(a.getAuthority()));
    }

    private AlertIncidentDto toIncidentDto(IntegrationAlertIncident i) {
        return AlertIncidentDto.builder()
                .id(i.getId())
                .ruleId(i.getRuleId())
                .userId(i.getUserId())
                .fingerprint(i.getFingerprint())
                .componentType(i.getComponentType())
                .componentId(i.getComponentId())
                .componentName(i.getComponentName())
                .conditionType(i.getConditionType())
                .severity(i.getSeverity())
                .status(i.getStatus())
                .title(i.getTitle())
                .summary(i.getSummary())
                .currentValue(i.getCurrentValue())
                .thresholdValue(i.getThresholdValue())
                .occurrenceCount(i.getOccurrenceCount())
                .firstDetectedAt(i.getFirstDetectedAt())
                .lastDetectedAt(i.getLastDetectedAt())
                .acknowledgedAt(i.getAcknowledgedAt())
                .acknowledgedBy(i.getAcknowledgedBy())
                .resolvedAt(i.getResolvedAt())
                .resolvedBy(i.getResolvedBy())
                .resolutionNotes(i.getResolutionNotes())
                .lastNotifiedAt(i.getLastNotifiedAt())
                .createdAt(i.getCreatedAt())
                .updatedAt(i.getUpdatedAt())
                .build();
    }

    private AlertRuleDto toRuleDto(IntegrationAlertRule r) {
        return AlertRuleDto.builder()
                .id(r.getId())
                .userId(r.getUserId())
                .ruleName(r.getRuleName())
                .conditionType(r.getConditionType())
                .severity(r.getSeverity())
                .thresholdValue(r.getThresholdValue())
                .windowMinutes(r.getWindowMinutes())
                .cooldownMinutes(r.getCooldownMinutes())
                .notificationChannel(r.getNotificationChannel())
                .enabled(r.getEnabled())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }

    private AlertNotificationLogDto toLogDto(IntegrationAlertNotificationLog l) {
        return AlertNotificationLogDto.builder()
                .id(l.getId())
                .incidentId(l.getIncidentId())
                .userId(l.getUserId())
                .channel(l.getChannel())
                .recipient(l.getRecipient())
                .status(l.getStatus())
                .subject(l.getSubject())
                .errorMessage(l.getErrorMessage())
                .sentAt(l.getSentAt())
                .build();
    }
}
