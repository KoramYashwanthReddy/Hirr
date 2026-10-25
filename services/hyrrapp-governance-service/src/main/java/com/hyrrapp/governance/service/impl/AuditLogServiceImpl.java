package com.hyrrapp.governance.service.impl;

import com.hyrrapp.governance.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.governance.dto.AuditLogResponse;
import com.hyrrapp.governance.dto.AuditLogStatsResponse;
import com.hyrrapp.governance.dto.CreateAuditLogRequest;
import com.hyrrapp.governance.model.GovernanceAuditLog;
import com.hyrrapp.governance.repository.GovernanceAuditLogRepository;
import com.hyrrapp.governance.service.AuditIntegrityService;
import com.hyrrapp.governance.service.AuditLogService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private final GovernanceAuditLogRepository auditLogRepository;
    private final AuditIntegrityService auditIntegrityService;

    @Override
    @Transactional
    public synchronized AuditLogResponse recordAuditLog(CreateAuditLogRequest request) {
        String prevHash = auditLogRepository.findTopByOrderByTimestampDesc()
                .map(GovernanceAuditLog::getIntegrityHash)
                .filter(h -> h != null && !h.isBlank())
                .orElse("GENESIS_BLOCK");

        String eventRef = (request.getEventRef() != null && !request.getEventRef().isBlank())
                ? request.getEventRef()
                : "AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        String sanitizedMetadata = auditIntegrityService.sanitizeMetadata(request.getSanitizedMetadata());

        GovernanceAuditLog logEntity = GovernanceAuditLog.builder()
                .eventRef(eventRef)
                .actorId(request.getActorId())
                .actorEmail(request.getActorEmail() != null ? request.getActorEmail() : "unknown@hyrrapp.com")
                .targetId(request.getTargetId())
                .targetEmail(request.getTargetEmail())
                .action(request.getAction())
                .category(request.getCategory() != null ? request.getCategory() : (request.getResourceType() != null ? request.getResourceType() : "GOVERNANCE"))
                .outcome(request.getOutcome() != null ? request.getOutcome() : "SUCCESS")
                .severity(request.getSeverity() != null ? request.getSeverity() : "INFO")
                .tenantId(request.getTenantId())
                .correlationId(request.getCorrelationId())
                .details(request.getDetails())
                .sanitizedMetadata(sanitizedMetadata)
                .ipAddress(request.getIpAddress())
                .previousHash(prevHash)
                .timestamp(LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS))
                .build();

        String currentHash = auditIntegrityService.computeHash(logEntity, prevHash);
        logEntity.setIntegrityHash(currentHash);

        GovernanceAuditLog saved = auditLogRepository.save(logEntity);
        log.debug("Recorded governance audit log id={}, eventRef={}, hash={}", saved.getId(), saved.getEventRef(), saved.getIntegrityHash());
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogs(
            String actorEmail,
            String action,
            String outcome,
            String severity,
            Long tenantId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    ) {
        Specification<GovernanceAuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (actorEmail != null && !actorEmail.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("actorEmail")), actorEmail.toLowerCase()));
            }
            if (action != null && !action.isBlank()) {
                predicates.add(cb.equal(root.get("action"), action));
            }
            if (outcome != null && !outcome.isBlank()) {
                predicates.add(cb.equal(root.get("outcome"), outcome));
            }
            if (severity != null && !severity.isBlank()) {
                predicates.add(cb.equal(root.get("severity"), severity));
            }
            if (tenantId != null) {
                predicates.add(cb.equal(root.get("tenantId"), tenantId));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), endDate));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return auditLogRepository.findAll(spec, pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public AuditLogResponse getAuditLogById(Long id) {
        return auditLogRepository.findById(id)
                .map(this::mapToResponse)
                .orElseThrow(() -> new IllegalArgumentException("Audit log not found with ID: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public AuditLogStatsResponse getAuditStats() {
        List<GovernanceAuditLog> allLogs = auditLogRepository.findAllByOrderByTimestampAsc();
        long total = allLogs.size();
        long successCount = allLogs.stream().filter(l -> "SUCCESS".equalsIgnoreCase(l.getOutcome())).count();
        long failureCount = allLogs.stream().filter(l -> "FAILURE".equalsIgnoreCase(l.getOutcome())).count();
        long criticalCount = allLogs.stream().filter(l -> "CRITICAL".equalsIgnoreCase(l.getSeverity())).count();

        Map<String, Long> byAction = allLogs.stream()
                .filter(l -> l.getAction() != null)
                .collect(Collectors.groupingBy(GovernanceAuditLog::getAction, Collectors.counting()));

        Map<String, Long> bySeverity = allLogs.stream()
                .filter(l -> l.getSeverity() != null)
                .collect(Collectors.groupingBy(GovernanceAuditLog::getSeverity, Collectors.counting()));

        AuditIntegrityVerificationResultDto verifyResult = auditIntegrityService.verifyIntegrity(allLogs);

        return AuditLogStatsResponse.builder()
                .totalEvents(total)
                .successCount(successCount)
                .failureCount(failureCount)
                .criticalCount(criticalCount)
                .eventsByAction(byAction)
                .eventsBySeverity(bySeverity)
                .integrityChainValid(verifyResult.isChainValid())
                .verifiedChainLength(verifyResult.getValidRecordsCount())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AuditIntegrityVerificationResultDto verifyChainIntegrity() {
        List<GovernanceAuditLog> logs = auditLogRepository.findAllByOrderByTimestampAsc();
        return auditIntegrityService.verifyIntegrity(logs);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportAuditLogsCsv() {
        List<GovernanceAuditLog> logs = auditLogRepository.findAllByOrderByTimestampAsc();
        return auditIntegrityService.exportToCsv(logs);
    }

    private AuditLogResponse mapToResponse(GovernanceAuditLog log) {
        return AuditLogResponse.builder()
                .id(log.getId())
                .eventRef(log.getEventRef())
                .actorId(log.getActorId())
                .actorEmail(log.getActorEmail())
                .targetId(log.getTargetId())
                .targetEmail(log.getTargetEmail())
                .action(log.getAction())
                .category(log.getCategory())
                .resourceType(log.getCategory())
                .resourceId(log.getTargetId() != null ? String.valueOf(log.getTargetId()) : null)
                .outcome(log.getOutcome())
                .severity(log.getSeverity())
                .tenantId(log.getTenantId())
                .correlationId(log.getCorrelationId())
                .details(log.getDetails())
                .sanitizedMetadata(log.getSanitizedMetadata())
                .ipAddress(log.getIpAddress())
                .integrityHash(log.getIntegrityHash())
                .previousHash(log.getPreviousHash())
                .timestamp(log.getTimestamp())
                .build();
    }
}
