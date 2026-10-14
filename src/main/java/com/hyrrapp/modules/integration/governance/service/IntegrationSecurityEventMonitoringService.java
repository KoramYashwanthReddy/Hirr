package com.hyrrapp.modules.integration.governance.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertIncident;
import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertIncidentRepository;
import com.hyrrapp.modules.integration.governance.dto.SecurityEventAlertDto;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import com.hyrrapp.modules.integration.logs.util.IntegrationLogSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationSecurityEventMonitoringService {

    private final IntegrationAlertIncidentRepository alertIncidentRepository;

    @Transactional
    public void recordSecurityIncident(
            Long companyId,
            Long userId,
            GovernanceEventType eventType,
            GovernanceEventSeverity severity,
            String details
    ) {
        String fingerprint = String.format("gov:sec:%s:%s",
                eventType != null ? eventType.name().toLowerCase() : "unknown",
                companyId != null ? companyId : "platform");

        Set<AlertStatus> activeStatuses = Set.of(AlertStatus.ACTIVE, AlertStatus.ACKNOWLEDGED);
        Optional<IntegrationAlertIncident> existingOpt = alertIncidentRepository.findByFingerprintAndStatusIn(fingerprint, activeStatuses);

        LocalDateTime now = LocalDateTime.now();
        String sanitizedDetails = IntegrationLogSanitizer.sanitize(details);

        if (existingOpt.isPresent()) {
            IntegrationAlertIncident incident = existingOpt.get();
            incident.setLastDetectedAt(now);
            incident.setOccurrenceCount((incident.getOccurrenceCount() != null ? incident.getOccurrenceCount() : 1) + 1);
            incident.setSummary(sanitizedDetails);
            alertIncidentRepository.save(incident);
            log.warn("Incremented security incident occurrence for fingerprint {}: total {}", fingerprint, incident.getOccurrenceCount());
        } else {
            AlertSeverity alertSeverity = mapSeverity(severity);
            IntegrationAlertIncident incident = IntegrationAlertIncident.builder()
                    .userId(userId)
                    .fingerprint(fingerprint)
                    .componentType("INTEGRATION_GOVERNANCE")
                    .componentName("Security Governance Monitor")
                    .conditionType(AlertConditionType.INTEGRATION_FAILURE_SPIKE)
                    .severity(alertSeverity)
                    .status(AlertStatus.ACTIVE)
                    .title("Security Governance Alert: " + (eventType != null ? eventType.name() : "SECURITY_EVENT"))
                    .summary(sanitizedDetails)
                    .firstDetectedAt(now)
                    .lastDetectedAt(now)
                    .occurrenceCount(1)
                    .build();
            alertIncidentRepository.save(incident);
            log.warn("Opened new security incident for fingerprint {}: {}", fingerprint, sanitizedDetails);
        }
    }

    @Transactional(readOnly = true)
    public Page<SecurityEventAlertDto> getSecurityEvents(
            UserPrincipal principal,
            Long companyId,
            Pageable pageable
    ) {
        boolean isSuperAdmin = isSuperAdmin(principal);
        Long userId = principal != null ? principal.getId() : null;

        return alertIncidentRepository.searchIncidents(
                isSuperAdmin,
                userId,
                null,
                null,
                "INTEGRATION_GOVERNANCE",
                null,
                null,
                pageable
        ).map(i -> SecurityEventAlertDto.builder()
                .incidentId(i.getId())
                .fingerprint(i.getFingerprint())
                .title(i.getTitle() != null ? i.getTitle() : i.getComponentName())
                .summary(i.getSummary())
                .severity(i.getSeverity())
                .status(i.getStatus())
                .occurrenceCount(i.getOccurrenceCount())
                .firstDetectedAt(i.getFirstDetectedAt())
                .lastDetectedAt(i.getLastDetectedAt())
                .build()
        );
    }

    private AlertSeverity mapSeverity(GovernanceEventSeverity severity) {
        if (severity == null) return AlertSeverity.INFO;
        return switch (severity) {
            case CRITICAL -> AlertSeverity.CRITICAL;
            case HIGH -> AlertSeverity.ERROR;
            case MEDIUM -> AlertSeverity.WARNING;
            case LOW, INFO -> AlertSeverity.INFO;
        };
    }

    private boolean isSuperAdmin(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null &&
                principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }
}
