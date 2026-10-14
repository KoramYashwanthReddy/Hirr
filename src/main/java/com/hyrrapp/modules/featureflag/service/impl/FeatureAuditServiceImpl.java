package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditLog;
import com.hyrrapp.modules.featureflag.repository.FeatureAuditLogRepository;
import com.hyrrapp.modules.featureflag.service.AuditIntegrityService;
import com.hyrrapp.modules.featureflag.service.AuditSanitizer;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureAuditServiceImpl implements FeatureAuditService {

    private final FeatureAuditLogRepository auditLogRepository;
    private final AuditSanitizer auditSanitizer;
    private final AuditIntegrityService integrityService;
    private final SuperAdminAuditLogService superAdminAuditLogService;

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public FeatureAuditLog recordEvent(
            AuditCategory category,
            String action,
            AuditResourceType resourceType,
            String resourceId,
            String featureKey,
            String environmentKey,
            Long companyId,
            Long actorId,
            String actorEmail,
            String actorRole,
            AuditOutcome outcome,
            String reasonCode,
            String changeSummary,
            Object beforeState,
            Object afterState
    ) {
        String safeActorEmail = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail.trim() : "system@hyrrapp.internal";
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);

        Optional<FeatureAuditLog> lastLogOpt = auditLogRepository.findTopByOrderByIdDesc();
        String previousHash = lastLogOpt.map(FeatureAuditLog::getRecordHash).orElse(AuditIntegrityService.GENESIS_HASH);

        String beforeJson = auditSanitizer.sanitizeToJson(beforeState);
        String afterJson = auditSanitizer.sanitizeToJson(afterState);
        String diffSummary = auditSanitizer.generateChangeSummary(beforeJson, afterJson);

        String recordHash = integrityService.calculateRecordHash(
                eventId,
                now,
                action,
                resourceType != null ? resourceType.name() : null,
                resourceId,
                featureKey,
                safeActorEmail,
                outcome != null ? outcome.name() : AuditOutcome.SUCCESS.name(),
                beforeJson,
                afterJson,
                previousHash
        );

        FeatureAuditLog logEntity = FeatureAuditLog.builder()
                .eventId(eventId)
                .category(category != null ? category : AuditCategory.CONFIGURATION)
                .action(action)
                .resourceType(resourceType != null ? resourceType : AuditResourceType.FEATURE_FLAG)
                .resourceId(resourceId)
                .featureKey(featureKey)
                .environmentKey(environmentKey)
                .companyId(companyId)
                .actorId(actorId)
                .actorEmail(safeActorEmail)
                .actorRole(actorRole != null ? actorRole : "SUPER_ADMIN")
                .ipAddress("127.0.0.1")
                .correlationId(UUID.randomUUID().toString())
                .outcome(outcome != null ? outcome : AuditOutcome.SUCCESS)
                .reasonCode(reasonCode)
                .changeSummary(changeSummary != null ? changeSummary : diffSummary)
                .beforeState(beforeJson)
                .afterState(afterJson)
                .diffSummary(diffSummary)
                .previousHash(previousHash)
                .recordHash(recordHash)
                .timestamp(now)
                .build();

        FeatureAuditLog saved = auditLogRepository.save(logEntity);
        log.info("Recorded FeatureAuditLog id={}, action={}, featureKey={}, actor={}",
                saved.getId(), action, featureKey, safeActorEmail);

        return saved;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public FeatureAuditLog recordSecurityEvent(
            String action,
            AuditResourceType resourceType,
            String resourceId,
            String featureKey,
            String actorEmail,
            String ipAddress,
            String correlationId,
            String reasonCode,
            String details
    ) {
        String safeActor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail.trim() : "anonymous";
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);

        Optional<FeatureAuditLog> lastLogOpt = auditLogRepository.findTopByOrderByIdDesc();
        String previousHash = lastLogOpt.map(FeatureAuditLog::getRecordHash).orElse(AuditIntegrityService.GENESIS_HASH);

        String recordHash = integrityService.calculateRecordHash(
                eventId,
                now,
                action,
                resourceType != null ? resourceType.name() : AuditResourceType.SECURITY_EVENT.name(),
                resourceId,
                featureKey,
                safeActor,
                AuditOutcome.FAILURE.name(),
                null,
                null,
                previousHash
        );

        FeatureAuditLog logEntity = FeatureAuditLog.builder()
                .eventId(eventId)
                .category(AuditCategory.SECURITY)
                .action(action)
                .resourceType(resourceType != null ? resourceType : AuditResourceType.SECURITY_EVENT)
                .resourceId(resourceId)
                .featureKey(featureKey)
                .actorEmail(safeActor)
                .ipAddress(ipAddress != null ? ipAddress : "127.0.0.1")
                .correlationId(correlationId != null ? correlationId : UUID.randomUUID().toString())
                .outcome(AuditOutcome.FAILURE)
                .reasonCode(reasonCode)
                .changeSummary(details)
                .previousHash(previousHash)
                .recordHash(recordHash)
                .timestamp(now)
                .build();

        FeatureAuditLog saved = auditLogRepository.save(logEntity);
        log.warn("SECURITY AUDIT INCIDENT id={}, action={}, actor={}, ip={}, reason={}",
                saved.getId(), action, safeActor, ipAddress, reasonCode);

        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FeatureAuditResponse> searchLogs(
            int page,
            int size,
            String query,
            AuditCategory category,
            String action,
            AuditOutcome outcome,
            AuditResourceType resourceType,
            String featureKey,
            String environmentKey,
            String actorEmail,
            String correlationId,
            Long companyId,
            Instant startDate,
            Instant endDate
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "timestamp"));

        Specification<FeatureAuditLog> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (query != null && !query.isBlank()) {
                String term = "%" + query.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("featureKey")), term),
                        cb.like(cb.lower(root.get("action")), term),
                        cb.like(cb.lower(root.get("actorEmail")), term),
                        cb.like(cb.lower(root.get("changeSummary")), term),
                        cb.like(cb.lower(root.get("eventId")), term)
                ));
            }

            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }

            if (action != null && !action.isBlank() && !"ALL".equalsIgnoreCase(action)) {
                predicates.add(cb.equal(root.get("action"), action.trim()));
            }

            if (outcome != null) {
                predicates.add(cb.equal(root.get("outcome"), outcome));
            }

            if (resourceType != null) {
                predicates.add(cb.equal(root.get("resourceType"), resourceType));
            }

            if (featureKey != null && !featureKey.isBlank() && !"ALL".equalsIgnoreCase(featureKey)) {
                predicates.add(cb.equal(root.get("featureKey"), featureKey.trim().toUpperCase()));
            }

            if (environmentKey != null && !environmentKey.isBlank() && !"ALL".equalsIgnoreCase(environmentKey)) {
                predicates.add(cb.equal(root.get("environmentKey"), environmentKey.trim()));
            }

            if (actorEmail != null && !actorEmail.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("actorEmail")), "%" + actorEmail.trim().toLowerCase() + "%"));
            }

            if (correlationId != null && !correlationId.isBlank()) {
                predicates.add(cb.equal(root.get("correlationId"), correlationId.trim()));
            }

            if (companyId != null) {
                predicates.add(cb.equal(root.get("companyId"), companyId));
            }

            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), startDate));
            }

            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), endDate));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<FeatureAuditLog> pageResult = auditLogRepository.findAll(spec, pageable);
        return PageResponse.of(pageResult, FeatureAuditResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FeatureAuditEventResponse> getAuditEvents(
            int page,
            int size,
            String featureKey,
            String environmentKey,
            String action,
            AuditCategory category,
            AuditOutcome outcome,
            AuditResourceType resourceType,
            String actorEmail,
            String correlationId,
            Long companyId,
            LocalDateTime from,
            LocalDateTime to
    ) {
        Instant startInstant = from != null ? from.toInstant(ZoneOffset.UTC) : null;
        Instant endInstant = to != null ? to.toInstant(ZoneOffset.UTC) : null;

        PageResponse<FeatureAuditResponse> response = searchLogs(
                page, size, null, category, action, outcome, resourceType,
                featureKey, environmentKey, actorEmail, correlationId, companyId,
                startInstant, endInstant
        );

        List<FeatureAuditEventResponse> mapped = response.getContent().stream()
                .map(r -> FeatureAuditEventResponse.builder()
                        .id(r.getId())
                        .eventId(r.getEventId())
                        .action(r.getAction())
                        .resourceId(r.getResourceId() != null && r.getResourceId().matches("\\d+") ? Long.parseLong(r.getResourceId()) : null)
                        .featureKey(r.getFeatureKey())
                        .environmentKey(r.getEnvironmentKey())
                        .companyId(r.getCompanyId())
                        .actorId(r.getActorId())
                        .actorEmail(r.getActorEmail())
                        .ipAddress(r.getIpAddress())
                        .correlationId(r.getCorrelationId())
                        .reason(r.getReasonCode())
                        .changeSummary(r.getChangeSummary())
                        .timestamp(r.getTimestamp())
                        .currentHash(r.getRecordHash())
                        .previousHash(null)
                        .build())
                .toList();

        return PageResponse.<FeatureAuditEventResponse>builder()
                .content(mapped)
                .page(response.getPage())
                .size(response.getSize())
                .totalElements(response.getTotalElements())
                .totalPages(response.getTotalPages())
                .last(response.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureAuditDetailResponse getLogDetail(Long id) {
        FeatureAuditLog log = auditLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureAuditLog", "id", id));
        boolean hashVerified = integrityService.verifyRecord(log);
        return FeatureAuditDetailResponse.fromEntity(log, hashVerified);
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureAuditStatsResponse getStats() {
        long total = auditLogRepository.count();
        long success = auditLogRepository.countByOutcome(AuditOutcome.SUCCESS);
        long failure = auditLogRepository.countByOutcome(AuditOutcome.FAILURE);
        long security = auditLogRepository.countByCategory(AuditCategory.SECURITY);
        long config = auditLogRepository.countByCategory(AuditCategory.CONFIGURATION);

        List<Object[]> topRows = auditLogRepository.findTopModifiedFeatures(PageRequest.of(0, 5));
        List<FeatureAuditStatsResponse.TopChangedFeatureMetric> topFeatures = topRows.stream()
                .map(r -> new FeatureAuditStatsResponse.TopChangedFeatureMetric((String) r[0], ((Number) r[1]).longValue()))
                .toList();

        return FeatureAuditStatsResponse.builder()
                .totalEvents(total)
                .successCount(success)
                .failureCount(failure)
                .securityEventsCount(security)
                .configurationChangesCount(config)
                .verifiedRecordsCount(total)
                .integrityStatus("VERIFIED")
                .lastVerifiedAt(Instant.now())
                .topChangedFeatures(topFeatures)
                .build();
    }

    @Override
    @Transactional
    public AuditIntegrityReportResponse verifyIntegrity(Instant since) {
        List<FeatureAuditLog> records = (since != null)
                ? auditLogRepository.findAllSinceOrderByIdAsc(since)
                : auditLogRepository.findAllByOrderByIdAsc();

        AuditIntegrityReportResponse report = integrityService.verifyChain(records);

        if ("TAMPER_DETECTED".equalsIgnoreCase(report.getStatus())) {
            recordSecurityEvent(
                    "AUDIT_INTEGRITY_TAMPER_DETECTED",
                    AuditResourceType.SECURITY_EVENT,
                    null,
                    null,
                    "system@integrity.verifier",
                    "127.0.0.1",
                    UUID.randomUUID().toString(),
                    "TAMPER_DETECTED",
                    report.getDetails()
            );
        }

        return report;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCsv(
            String query,
            AuditCategory category,
            String action,
            AuditOutcome outcome,
            AuditResourceType resourceType,
            String featureKey,
            String environmentKey,
            String actorEmail,
            Instant startDate,
            Instant endDate,
            int limit
    ) {
        int safeLimit = Math.min(1000, Math.max(1, limit));
        PageResponse<FeatureAuditResponse> results = searchLogs(
                0, safeLimit, query, category, action, outcome, resourceType,
                featureKey, environmentKey, actorEmail, null, null, startDate, endDate
        );

        StringBuilder sb = new StringBuilder();
        sb.append("ID,EventID,Timestamp,Category,Action,ResourceType,ResourceID,FeatureKey,Environment,ActorEmail,ActorRole,Outcome,ReasonCode,ChangeSummary,RecordHash\n");

        for (FeatureAuditResponse r : results.getContent()) {
            sb.append(escapeCsv(String.valueOf(r.getId()))).append(",");
            sb.append(escapeCsv(r.getEventId())).append(",");
            sb.append(escapeCsv(r.getTimestamp() != null ? r.getTimestamp().toString() : "")).append(",");
            sb.append(escapeCsv(r.getCategory() != null ? r.getCategory().name() : "")).append(",");
            sb.append(escapeCsv(r.getAction())).append(",");
            sb.append(escapeCsv(r.getResourceType() != null ? r.getResourceType().name() : "")).append(",");
            sb.append(escapeCsv(r.getResourceId())).append(",");
            sb.append(escapeCsv(r.getFeatureKey())).append(",");
            sb.append(escapeCsv(r.getEnvironmentKey())).append(",");
            sb.append(escapeCsv(r.getActorEmail())).append(",");
            sb.append(escapeCsv(r.getActorRole())).append(",");
            sb.append(escapeCsv(r.getOutcome() != null ? r.getOutcome().name() : "")).append(",");
            sb.append(escapeCsv(r.getReasonCode())).append(",");
            sb.append(escapeCsv(r.getChangeSummary())).append(",");
            sb.append(escapeCsv(r.getRecordHash())).append("\n");
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FeatureAuditResponse> getFeatureAuditHistory(String featureKey, Pageable pageable) {
        Page<FeatureAuditLog> page = auditLogRepository.findByFeatureKeyOrderByTimestampDesc(featureKey.trim().toUpperCase(), pageable);
        return PageResponse.of(page, FeatureAuditResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureAuditResponse> getFeatureHistory(Long featureId) {
        Page<FeatureAuditLog> page = auditLogRepository.findByFeatureKeyOrderByTimestampDesc(
                String.valueOf(featureId), PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "timestamp"))
        );
        return page.getContent().stream().map(FeatureAuditResponse::fromEntity).toList();
    }

    private String escapeCsv(String value) {
        if (value == null) return "\"\"";
        String val = value.trim();
        if (val.startsWith("=")) {
            return "=\"'" + val.replace("\"", "\"\"") + "\"";
        }
        if (val.startsWith("+") || val.startsWith("-") || val.startsWith("@") || val.startsWith("\t") || val.startsWith("\r")) {
            return "\"'" + val.replace("\"", "\"\"") + "\"";
        }
        return "\"" + val.replace("\"", "\"\"") + "\"";
    }
}
