package com.hyrrapp.modules.billing.security.abuse;

import com.hyrrapp.common.communication.resilience.CircuitBreaker;
import com.hyrrapp.common.communication.resilience.CircuitBreakerRegistry;
import com.hyrrapp.modules.billing.audit.AuditActionOutcome;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.*;
import com.hyrrapp.modules.billing.security.protection.SensitiveDataRedactor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class BillingSecurityIncidentServiceImpl implements BillingSecurityIncidentService {

    private final BillingSecurityIncidentRepository incidentRepository;
    private final SensitiveDataRedactor redactor;
    private final BillingAuditTrailService auditTrailService;
    private final BillingRestrictionService restrictionService;

    @Autowired(required = false)
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Override
    @Transactional
    public BillingSecurityIncidentDto recordIncident(BillingSecurityIncidentDto dto) {
        if (dto == null) {
            return null;
        }

        LocalDateTime now = LocalDateTime.now();
        String type = dto.getIncidentType() != null ? dto.getIncidentType() : "BILLING_ABUSE_UNKNOWN";
        String actor = dto.getActorId();
        String ip = dto.getClientIp();

        // 1. Deduplication: Check if there's an active incident for same actor/ip in the last 60 seconds
        LocalDateTime window = now.minusSeconds(60);
        List<BillingSecurityIncidentEntity> recent = incidentRepository.findRecentActiveIncidents(type, actor, ip, window);

        if (!recent.isEmpty()) {
            BillingSecurityIncidentEntity existing = recent.get(0);
            existing.setEventCount(existing.getEventCount() + 1);
            existing.setLastObservedAt(now);
            if (dto.getSummary() != null && !dto.getSummary().isBlank()) {
                existing.setSummary(redactor.redact(dto.getSummary()));
            }
            incidentRepository.saveAndFlush(existing);
            log.warn("Deduplicated repeated security incident [{}]: type={}, count={}",
                    existing.getIncidentId(), existing.getIncidentType(), existing.getEventCount());
            return mapToDto(existing);
        }

        // 2. Redact sensitive info from details and summary
        String sanitizedSummary = redactor.redact(dto.getSummary());
        String sanitizedDetails = dto.getDetailsJson() != null ? redactor.redactJson(dto.getDetailsJson()) : null;

        BillingSecurityIncidentEntity entity = BillingSecurityIncidentEntity.builder()
                .incidentId(dto.getIncidentId() != null ? dto.getIncidentId() : "inc_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .incidentType(type)
                .severity(dto.getSeverity() != null ? dto.getSeverity() : "HIGH")
                .actorId(actor)
                .actorEmail(dto.getActorEmail())
                .tenantId(dto.getTenantId())
                .clientIp(ip)
                .endpoint(dto.getEndpoint())
                .correlationId(dto.getCorrelationId() != null ? dto.getCorrelationId() : UUID.randomUUID().toString())
                .summary(sanitizedSummary != null ? sanitizedSummary : "Security anomaly detected")
                .detailsJson(sanitizedDetails)
                .status("NEW")
                .eventCount(1)
                .lastObservedAt(now)
                .createdAt(now)
                .build();

        BillingSecurityIncidentEntity saved = incidentRepository.saveAndFlush(entity);
        log.warn("Recorded NEW billing security incident [{}]: type={}, severity={}, actor={}, ip={}",
                saved.getIncidentId(), saved.getIncidentType(), saved.getSeverity(), saved.getActorId(), saved.getClientIp());

        // 3. Record audit trail
        if (auditTrailService != null) {
            try {
                auditTrailService.recordSecurityEvent(
                        "SECURITY_INCIDENT_CREATED",
                        "BILLING_INCIDENT",
                        saved.getIncidentId(),
                        AuditActionOutcome.SUCCESS,
                        saved.getSeverity(),
                        saved.getSummary(),
                        "Automated abuse detection trigger: " + saved.getIncidentType(),
                        saved.getClientIp() != null ? saved.getClientIp() : "SYSTEM",
                        saved.getCorrelationId()
                );
            } catch (Exception ex) {
                log.warn("Failed recording audit event for incident [{}]: {}", saved.getIncidentId(), ex.getMessage());
            }
        }

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BillingSecurityIncidentDto> searchIncidents(
            String status,
            String severity,
            String incidentType,
            String tenantId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    ) {
        return incidentRepository.searchIncidents(
                status, severity, incidentType, tenantId, startDate, endDate, pageable
        ).map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingSecurityIncidentDto getIncident(String incidentId) {
        return incidentRepository.findByIncidentId(incidentId)
                .map(this::mapToDto)
                .orElse(null);
    }

    @Override
    @Transactional
    public BillingSecurityIncidentDto updateInvestigationStatus(
            String incidentId,
            UpdateIncidentStatusRequest request,
            String operator
    ) {
        BillingSecurityIncidentEntity entity = incidentRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found: " + incidentId));

        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            entity.setStatus(request.getStatus().toUpperCase());
        }
        if (request.getInvestigationNotes() != null) {
            entity.setInvestigationNotes(request.getInvestigationNotes());
        }
        entity.setInvestigatedBy(operator != null ? operator : "SUPER_ADMIN");
        if ("RESOLVED".equalsIgnoreCase(entity.getStatus()) || "FALSE_POSITIVE".equalsIgnoreCase(entity.getStatus())) {
            entity.setResolvedAt(LocalDateTime.now());
        }

        BillingSecurityIncidentEntity saved = incidentRepository.saveAndFlush(entity);
        log.info("Updated billing incident [{}] status to [{}]: operator={}", incidentId, saved.getStatus(), operator);

        if (auditTrailService != null) {
            try {
                auditTrailService.recordSecurityEvent(
                        "INCIDENT_STATUS_UPDATED",
                        "BILLING_INCIDENT",
                        saved.getIncidentId(),
                        AuditActionOutcome.SUCCESS,
                        "MEDIUM",
                        "Updated incident status to " + saved.getStatus(),
                        saved.getInvestigationNotes(),
                        "SYSTEM",
                        saved.getCorrelationId()
                );
            } catch (Exception ex) {
                log.warn("Failed auditing incident update: {}", ex.getMessage());
            }
        }

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingSecurityMetricsDto getMetrics() {
        long total = incidentRepository.count();
        long open = incidentRepository.countByStatus("NEW") + incidentRepository.countByStatus("INVESTIGATING");
        long highOrCrit = incidentRepository.countBySeverity("HIGH") + incidentRepository.countBySeverity("CRITICAL");
        long activeRestrictions = restrictionService.getActiveRestrictions().size();

        Map<String, Long> bySeverity = new HashMap<>();
        List<Object[]> grouped = incidentRepository.countGroupedBySeverity();
        for (Object[] row : grouped) {
            if (row.length >= 2 && row[0] != null && row[1] != null) {
                bySeverity.put(row[0].toString(), ((Number) row[1]).longValue());
            }
        }

        CircuitBreakerStatusDto cbDto = null;
        if (circuitBreakerRegistry != null) {
            CircuitBreaker cb = circuitBreakerRegistry.getOrCreate("razorpay");
            if (cb != null) {
                cbDto = CircuitBreakerStatusDto.builder()
                        .serviceName(cb.getTargetService())
                        .state(cb.getState().name())
                        .consecutiveFailures(0)
                        .failureThreshold(cb.getConfig().getFailureThreshold())
                        .totalCalls(0)
                        .build();
            }
        }

        return BillingSecurityMetricsDto.builder()
                .totalIncidents(total)
                .openIncidents(open)
                .highOrCriticalIncidents(highOrCrit)
                .activeRestrictions(activeRestrictions)
                .incidentsBySeverity(bySeverity)
                .circuitBreakerStatus(cbDto)
                .build();
    }

    private BillingSecurityIncidentDto mapToDto(BillingSecurityIncidentEntity entity) {
        return BillingSecurityIncidentDto.builder()
                .incidentId(entity.getIncidentId())
                .incidentType(entity.getIncidentType())
                .severity(entity.getSeverity())
                .actorId(entity.getActorId())
                .actorEmail(entity.getActorEmail())
                .tenantId(entity.getTenantId())
                .clientIp(entity.getClientIp())
                .endpoint(entity.getEndpoint())
                .correlationId(entity.getCorrelationId())
                .summary(entity.getSummary())
                .detailsJson(entity.getDetailsJson())
                .status(entity.getStatus())
                .eventCount(entity.getEventCount())
                .lastObservedAt(entity.getLastObservedAt())
                .investigatedBy(entity.getInvestigatedBy())
                .investigationNotes(entity.getInvestigationNotes())
                .resolvedAt(entity.getResolvedAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

