package com.hyrrapp.modules.billing.audit;

import com.hyrrapp.modules.billing.audit.dto.*;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class BillingAuditTrailServiceImpl implements BillingAuditTrailService {

    private final BillingAuditLogRepository auditLogRepository;
    private final AuditIntegrityService auditIntegrityService;

    public BillingAuditTrailServiceImpl(BillingAuditLogRepository auditLogRepository, AuditIntegrityService auditIntegrityService) {
        this.auditLogRepository = auditLogRepository;
        this.auditIntegrityService = auditIntegrityService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;

    public void setDomainEventPublisher(com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher) {
        this.domainEventPublisher = domainEventPublisher;
    }

    @Override
    @Transactional
    public BillingAuditLogDto recordEvent(BillingAuditEventRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Audit event request cannot be null");
        }

        // 1. Resolve Actor Context
        String actorEmail = request.getActorEmail();
        String actorRole = request.getActorRole();
        AuditActorType actorType = request.getActorType() != null ? request.getActorType() : AuditActorType.USER;

        if (actorEmail == null || actorEmail.isBlank()) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
                actorEmail = auth.getName();
                if (actorRole == null && !auth.getAuthorities().isEmpty()) {
                    actorRole = auth.getAuthorities().iterator().next().getAuthority();
                }
            } else {
                actorEmail = "system@hyrrapp.com";
                actorRole = "SYSTEM";
                actorType = AuditActorType.SYSTEM;
            }
        }

        String safeAction = request.getAction() != null ? request.getAction().trim().toUpperCase() : "UNKNOWN_ACTION";
        String safeOutcome = request.getOutcome() != null ? request.getOutcome().name() : "SUCCESS";
        String safeSeverity = request.getSeverity() != null ? request.getSeverity().trim().toUpperCase() : "INFO";
        String safeCategory = request.getEventCategory() != null ? request.getEventCategory().name() : "SUBSCRIPTION";

        String redactedSummary = redactSensitiveSecrets(request.getSafeSummary());
        String redactedDiff = redactSensitiveSecrets(request.getDiffJson());
        String redactedMetadata = redactSensitiveSecrets(request.getMetadataJson());
        String redactedReason = redactSensitiveSecrets(request.getReason());

        String eventId = "SEC-AUD-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);
        String correlationId = request.getCorrelationId() != null ? request.getCorrelationId() : "CORR-" + System.currentTimeMillis();

        // 2. Build Entity
        BillingAuditLogEntity entity = BillingAuditLogEntity.builder()
                .eventId(eventId)
                .actorId(request.getActorId())
                .actorEmail(actorEmail)
                .actorRole(actorRole != null ? actorRole : "USER")
                .actorType(actorType.name())
                .tenantId(request.getTenantId())
                .billingAccountId(request.getBillingAccountId())
                .organizationId(request.getOrganizationId())
                .eventCategory(safeCategory)
                .action(safeAction)
                .targetEntity(request.getTargetEntity() != null ? request.getTargetEntity() : "SYSTEM")
                .targetEntityId(request.getTargetEntityId() != null ? request.getTargetEntityId() : "0")
                .safeSummary(redactedSummary)
                .reason(redactedReason)
                .ipAddress(request.getIpAddress() != null ? request.getIpAddress() : "127.0.0.1")
                .outcome(safeOutcome)
                .severity(safeSeverity)
                .requestCorrelationId(correlationId)
                .causationId(request.getCausationId())
                .idempotencyKey(request.getIdempotencyKey())
                .diffJson(redactedDiff)
                .metadataJson(redactedMetadata)
                .chainPartitionKey("GLOBAL")
                .createdAt(LocalDateTime.now())
                .build();

        // 3. Apply Tamper-Evident Hash Chain
        auditIntegrityService.stampIntegrity(entity);

        // 4. Persist
        BillingAuditLogEntity saved = auditLogRepository.save(entity);

        // 5. Outbox Integration (Publish event asynchronously if publisher exists)
        if (domainEventPublisher != null) {
            try {
                domainEventPublisher.publish(com.hyrrapp.modules.automation.event.DomainEvent.builder()
                        .eventType(com.hyrrapp.modules.automation.enums.EventType.BILLING_AUDIT_EVENT_RECORDED)
                        .aggregateType("BillingAuditLog")
                        .aggregateId(saved.getId())
                        .correlationId(correlationId)
                        .causationId(request.getCausationId())
                        .payload(java.util.Map.of("action", safeAction, "outcome", safeOutcome, "eventId", saved.getEventId()))
                        .occurredAt(LocalDateTime.now())
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to publish audit outbox event: {}", ex.getMessage());
            }
        }

        if ("CRITICAL".equals(safeSeverity) || "HIGH".equals(safeSeverity) || "DENIED".equals(safeOutcome)) {
            log.warn("SECURITY AUDIT ALERT [{}][{}]: Action={} Actor={} Outcome={} Target={}:{} Details={}",
                    saved.getEventId(), safeSeverity, safeAction, actorEmail, safeOutcome,
                    saved.getTargetEntity(), saved.getTargetEntityId(), redactedSummary);
        } else {
            log.info("BILLING AUDIT [{}]: Action={} Actor={} Outcome={}", saved.getEventId(), safeAction, actorEmail, safeOutcome);
        }

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingAuditLogDto getEventByEventId(String eventId) {
        return auditLogRepository.findByEventId(eventId)
                .map(this::mapToDto)
                .orElseThrow(() -> new NoSuchElementException("Audit log event not found: " + eventId));
    }

    @Override
    @Transactional(readOnly = true)
    public BillingAuditLogDto getEventById(Long id) {
        return auditLogRepository.findById(id)
                .map(this::mapToDto)
                .orElseThrow(() -> new NoSuchElementException("Audit log not found with ID: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BillingAuditLogDto> searchEvents(
            String search,
            String action,
            String outcome,
            String severity,
            String eventCategory,
            Long billingAccountId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    ) {
        LocalDateTime queryStart = startDate != null ? startDate : LocalDateTime.of(2000, 1, 1, 0, 0);
        LocalDateTime queryEnd = endDate != null ? endDate : LocalDateTime.of(2099, 12, 31, 23, 59, 59);

        String filterAction = (action != null && !"ALL".equalsIgnoreCase(action.trim())) ? action.trim().toUpperCase() : null;
        String filterOutcome = (outcome != null && !"ALL".equalsIgnoreCase(outcome.trim())) ? outcome.trim().toUpperCase() : null;
        String filterSeverity = (severity != null && !"ALL".equalsIgnoreCase(severity.trim())) ? severity.trim().toUpperCase() : null;
        String filterCategory = (eventCategory != null && !"ALL".equalsIgnoreCase(eventCategory.trim())) ? eventCategory.trim().toUpperCase() : null;

        String searchTerm = (search != null && !search.isBlank()) ? "%" + search.trim().toLowerCase() + "%" : null;
        Page<BillingAuditLogEntity> paged = auditLogRepository.filterAuditLogsAdvanced(
                searchTerm, filterAction, filterOutcome, filterSeverity, filterCategory, billingAccountId, queryStart, queryEnd, pageable
        );

        return paged.map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BillingAuditLogDto> getEventsByBillingAccount(Long billingAccountId, Pageable pageable) {
        return auditLogRepository.findByBillingAccountId(billingAccountId, pageable).map(this::mapToDto);
    }

    @Override
    @Transactional
    public BillingAuditLogDto recordSubscriptionEvent(
            String action,
            String subscriptionId,
            Long billingAccountId,
            String summary,
            String diffJson,
            String correlationId
    ) {
        return recordEvent(BillingAuditEventRequest.builder()
                .action(action)
                .eventCategory(AuditEventCategory.SUBSCRIPTION)
                .targetEntity("SUBSCRIPTION")
                .targetEntityId(subscriptionId)
                .billingAccountId(billingAccountId)
                .safeSummary(summary)
                .diffJson(diffJson)
                .correlationId(correlationId)
                .outcome(AuditActionOutcome.SUCCESS)
                .severity("INFO")
                .build());
    }

    @Override
    @Transactional
    public BillingAuditLogDto recordPaymentEvent(
            String action,
            String paymentOrderId,
            Long billingAccountId,
            AuditActionOutcome outcome,
            String summary,
            String metadataJson,
            String correlationId
    ) {
        return recordEvent(BillingAuditEventRequest.builder()
                .action(action)
                .eventCategory(AuditEventCategory.PAYMENT)
                .targetEntity("PAYMENT_ORDER")
                .targetEntityId(paymentOrderId)
                .billingAccountId(billingAccountId)
                .outcome(outcome != null ? outcome : AuditActionOutcome.SUCCESS)
                .severity(outcome == AuditActionOutcome.FAILURE ? "WARNING" : "INFO")
                .safeSummary(summary)
                .metadataJson(metadataJson)
                .correlationId(correlationId)
                .build());
    }

    @Override
    @Transactional
    public BillingAuditLogDto recordRefundEvent(
            String action,
            String refundId,
            Long billingAccountId,
            AuditActionOutcome outcome,
            String reason,
            String summary,
            String metadataJson,
            String correlationId
    ) {
        return recordEvent(BillingAuditEventRequest.builder()
                .action(action)
                .eventCategory(AuditEventCategory.REFUND)
                .targetEntity("REFUND")
                .targetEntityId(refundId)
                .billingAccountId(billingAccountId)
                .outcome(outcome != null ? outcome : AuditActionOutcome.SUCCESS)
                .severity(outcome == AuditActionOutcome.REJECTED || outcome == AuditActionOutcome.FAILURE ? "WARNING" : "INFO")
                .reason(reason)
                .safeSummary(summary)
                .metadataJson(metadataJson)
                .correlationId(correlationId)
                .build());
    }

    @Override
    @Transactional
    public BillingAuditLogDto recordInvoiceEvent(
            String action,
            String invoiceId,
            Long billingAccountId,
            String summary,
            String metadataJson,
            String correlationId
    ) {
        return recordEvent(BillingAuditEventRequest.builder()
                .action(action)
                .eventCategory(AuditEventCategory.INVOICE)
                .targetEntity("INVOICE")
                .targetEntityId(invoiceId)
                .billingAccountId(billingAccountId)
                .safeSummary(summary)
                .metadataJson(metadataJson)
                .correlationId(correlationId)
                .outcome(AuditActionOutcome.SUCCESS)
                .severity("INFO")
                .build());
    }

    @Override
    @Transactional
    public BillingAuditLogDto recordPlanPricingEvent(
            String action,
            String planId,
            String summary,
            String diffJson,
            String reason,
            String correlationId
    ) {
        return recordEvent(BillingAuditEventRequest.builder()
                .action(action)
                .eventCategory(AuditEventCategory.PLAN_PRICING)
                .targetEntity("PLAN")
                .targetEntityId(planId)
                .safeSummary(summary)
                .diffJson(diffJson)
                .reason(reason)
                .correlationId(correlationId)
                .outcome(AuditActionOutcome.SUCCESS)
                .severity("INFO")
                .build());
    }

    @Override
    @Transactional
    public BillingAuditLogDto recordSecurityEvent(
            String action,
            String targetEntity,
            String targetEntityId,
            AuditActionOutcome outcome,
            String severity,
            String summary,
            String reason,
            String ipAddress,
            String correlationId
    ) {
        return recordEvent(BillingAuditEventRequest.builder()
                .action(action)
                .eventCategory(AuditEventCategory.SECURITY)
                .targetEntity(targetEntity)
                .targetEntityId(targetEntityId)
                .outcome(outcome != null ? outcome : AuditActionOutcome.DENIED)
                .severity(severity != null ? severity : "HIGH")
                .safeSummary(summary)
                .reason(reason)
                .ipAddress(ipAddress)
                .correlationId(correlationId)
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public AuditResourceTimelineDto getResourceTimeline(String resourceType, String resourceId) {
        List<BillingAuditLogEntity> entities = auditLogRepository
                .findByTargetEntityAndTargetEntityIdOrderByCreatedAtDesc(resourceType, resourceId);

        List<BillingAuditLogDto> dtos = entities.stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());

        return AuditResourceTimelineDto.builder()
                .targetEntity(resourceType)
                .targetEntityId(resourceId)
                .totalEvents(dtos.size())
                .timeline(dtos)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AuditMetricsOverviewDto getMetricsOverview() {
        long total = auditLogRepository.count();
        long success = auditLogRepository.countByOutcome("SUCCESS");
        long failure = auditLogRepository.countByOutcome("FAILURE");
        long denied = auditLogRepository.countByOutcome("DENIED");
        long warnings = auditLogRepository.countBySeverity("WARNING")
                + auditLogRepository.countBySeverity("HIGH")
                + auditLogRepository.countBySeverity("CRITICAL");

        Map<String, Long> categoryMap = new LinkedHashMap<>();
        for (AuditEventCategory cat : AuditEventCategory.values()) {
            categoryMap.put(cat.name(), auditLogRepository.countByEventCategory(cat.name()));
        }

        List<BillingAuditLogDto> recent = auditLogRepository.findTop50ByOrderByCreatedAtDesc().stream()
                .limit(10)
                .map(this::mapToDto)
                .collect(Collectors.toList());

        Optional<AuditIntegrityRunEntity> latestRun = auditIntegrityService.getRecentVerificationRuns().stream().findFirst();

        return AuditMetricsOverviewDto.builder()
                .totalAuditEvents(total)
                .successEvents(success)
                .failureEvents(failure)
                .deniedEvents(denied)
                .securityWarnings(warnings)
                .eventsByCategory(categoryMap)
                .auditSystemStatus("HEALTHY")
                .tamperResistance("ACTIVE_SHA256_HASH_CHAIN")
                .lastVerificationStatus(latestRun.map(r -> r.getStatus().name()).orElse("UNVERIFIED"))
                .lastVerificationTimestamp(latestRun.map(r -> r.getCompletedAt() != null ? r.getCompletedAt().toString() : r.getStartedAt().toString()).orElse(null))
                .recentEvents(recent)
                .build();
    }

    @Override
    @Transactional
    public byte[] exportAuditLogsCsv(
            String search,
            String action,
            String outcome,
            String severity,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Authentication auth
    ) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";

        Page<BillingAuditLogDto> response = searchEvents(
                search, action, outcome, severity, null, null, startDate, endDate,
                org.springframework.data.domain.PageRequest.of(0, 1000)
        );

        List<BillingAuditLogDto> logs = response.getContent();

        StringBuilder csv = new StringBuilder();
        csv.append("EVENT ID,TIMESTAMP,ACTOR EMAIL,ROLE,ACTOR TYPE,CATEGORY,ACTION,TARGET ENTITY,TARGET ID,OUTCOME,SEVERITY,SUMMARY,HASH,PREV HASH,IP ADDRESS\n");

        for (BillingAuditLogDto item : logs) {
            csv.append(escapeCsv(item.getEventId())).append(",")
                    .append(escapeCsv(item.getCreatedAt() != null ? item.getCreatedAt().toString() : "")).append(",")
                    .append(escapeCsv(item.getActorEmail())).append(",")
                    .append(escapeCsv(item.getActorRole())).append(",")
                    .append(escapeCsv(item.getActorType())).append(",")
                    .append(escapeCsv(item.getEventCategory())).append(",")
                    .append(escapeCsv(item.getAction())).append(",")
                    .append(escapeCsv(item.getTargetEntity())).append(",")
                    .append(escapeCsv(item.getTargetEntityId())).append(",")
                    .append(escapeCsv(item.getOutcome())).append(",")
                    .append(escapeCsv(item.getSeverity())).append(",")
                    .append(escapeCsv(item.getSafeSummary())).append(",")
                    .append(escapeCsv(item.getIntegrityHash())).append(",")
                    .append(escapeCsv(item.getPreviousRecordHash())).append(",")
                    .append(escapeCsv(item.getIpAddress())).append("\n");
        }

        // Record the export itself in the audit trail
        recordEvent(BillingAuditEventRequest.builder()
                .actorEmail(actor)
                .actorRole("ROLE_SUPER_ADMIN")
                .actorType(AuditActorType.SUPER_ADMIN)
                .action("EXPORT_BILLING_AUDIT_LOGS")
                .targetEntity("AUDIT_LOG")
                .targetEntityId("0")
                .eventCategory(AuditEventCategory.SECURITY)
                .safeSummary("Exported " + logs.size() + " audit records to CSV")
                .metadataJson("{\"recordCount\":" + logs.size() + "}")
                .build());

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String redactSensitiveSecrets(String text) {
        if (text == null) return null;
        String redacted = text;
        redacted = redacted.replaceAll(
                "(?i)(\"?\\b[a-z0-9_]*(?:password|secret|key|cvv|token|credential|card_number|cardnumber|card|pan)\\b\"?\\s*[:=]\\s*\"?)([^\"\\s,;\\}]+)(\"?)",
                "$1\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022$3"
        );
        redacted = redacted.replaceAll("(?i)(bearer\\s+)[a-zA-Z0-9_\\-\\.]+", "$1\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022");
        redacted = redacted.replaceAll("\\b(?:\\d[ -]*?){13,16}\\b", "[CARD_REDACTED]");
        return redacted;
    }

    /**
     * Defense against CSV formula injection (CSV Injection / Formula Injection CWE-1236).
     * If cell starts with '=', '+', '-', '@', '\t', or '\r', prefix with single quote "'".
     */
    private String escapeCsv(String val) {
        if (val == null) return "\"\"";
        String sanitized = val;
        if (!sanitized.isEmpty()) {
            char firstChar = sanitized.charAt(0);
            if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
                sanitized = "'" + sanitized;
            }
        }
        return "\"" + sanitized.replace("\"", "\"\"") + "\"";
    }

    private BillingAuditLogDto mapToDto(BillingAuditLogEntity e) {
        return BillingAuditLogDto.builder()
                .id(e.getId())
                .eventId(e.getEventId())
                .actorId(e.getActorId())
                .actorEmail(e.getActorEmail())
                .actorRole(e.getActorRole())
                .actorType(e.getActorType())
                .tenantId(e.getTenantId())
                .billingAccountId(e.getBillingAccountId())
                .organizationId(e.getOrganizationId())
                .eventCategory(e.getEventCategory())
                .action(e.getAction())
                .targetEntity(e.getTargetEntity())
                .targetEntityId(e.getTargetEntityId())
                .safeSummary(e.getSafeSummary())
                .reason(e.getReason())
                .ipAddress(e.getIpAddress())
                .outcome(e.getOutcome())
                .severity(e.getSeverity())
                .requestCorrelationId(e.getRequestCorrelationId())
                .causationId(e.getCausationId())
                .idempotencyKey(e.getIdempotencyKey())
                .diffJson(e.getDiffJson())
                .metadataJson(e.getMetadataJson())
                .integrityHash(e.getIntegrityHash())
                .previousRecordHash(e.getPreviousRecordHash())
                .chainPartitionKey(e.getChainPartitionKey())
                .chainSequence(e.getChainSequence())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
