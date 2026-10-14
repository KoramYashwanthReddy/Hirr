package com.hyrrapp.modules.integration.governance.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.dto.GovernanceAuditLogDto;
import com.hyrrapp.modules.integration.governance.dto.GovernanceAuditSearchRequest;
import com.hyrrapp.modules.integration.governance.dto.RecordAuditEventRequest;
import com.hyrrapp.modules.integration.governance.entity.IntegrationGovernanceAuditLog;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.governance.repository.IntegrationGovernanceAuditLogRepository;
import com.hyrrapp.modules.integration.logs.util.IntegrationLogSanitizer;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationGovernanceAuditService {

    public static final String GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000";

    private final IntegrationGovernanceAuditLogRepository auditLogRepository;
    private final IntegrationAuthorizationService authorizationService;

    @Transactional
    public synchronized IntegrationGovernanceAuditLog recordEvent(RecordAuditEventRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Audit request must not be null");
        }

        IntegrationScope scope = req.getScope() != null ? req.getScope() : IntegrationScope.PLATFORM;
        Long companyId = req.getCompanyId();

        // 1. Determine next sequence and previous hash
        Optional<IntegrationGovernanceAuditLog> latestOpt = companyId != null
                ? auditLogRepository.findTopByScopeAndCompanyIdOrderBySequenceNumberDesc(scope, companyId)
                : auditLogRepository.findTopByScopeAndCompanyIdIsNullOrderBySequenceNumberDesc(scope);

        long sequenceNumber = latestOpt.map(l -> l.getSequenceNumber() + 1).orElse(1L);
        String previousHash = latestOpt.map(IntegrationGovernanceAuditLog::getRecordHash).orElse(GENESIS_HASH);

        // 2. Sanitize user inputs and descriptions to prevent CRLF / secret leakage
        String sanitizedSummary = IntegrationLogSanitizer.sanitize(req.getActionSummary());
        String sanitizedDetails = req.getDetailsJson() != null ? IntegrationLogSanitizer.sanitize(req.getDetailsJson()) : null;
        String sanitizedJustification = req.getJustification() != null ? IntegrationLogSanitizer.sanitize(req.getJustification()) : null;

        LocalDateTime now = LocalDateTime.now();

        // 3. Compute deterministic canonical hash
        String recordHash = calculateRecordHash(
                sequenceNumber,
                previousHash,
                req.getEventType() != null ? req.getEventType().name() : "UNKNOWN",
                req.getSeverity() != null ? req.getSeverity().name() : "INFO",
                req.getActorEmail() != null ? req.getActorEmail() : "",
                companyId != null ? String.valueOf(companyId) : "",
                req.getResourceType() != null ? req.getResourceType() : "GENERAL",
                req.getResourceId() != null ? req.getResourceId() : "",
                sanitizedSummary,
                req.getOutcome() != null ? req.getOutcome().name() : "SUCCESS",
                now
        );

        IntegrationGovernanceAuditLog entity = IntegrationGovernanceAuditLog.builder()
                .sequenceNumber(sequenceNumber)
                .previousHash(previousHash)
                .recordHash(recordHash)
                .eventType(req.getEventType())
                .severity(req.getSeverity() != null ? req.getSeverity() : GovernanceEventSeverity.INFO)
                .actorUserId(req.getActorUserId())
                .actorEmail(req.getActorEmail())
                .actorRole(req.getActorRole())
                .companyId(companyId)
                .scope(scope)
                .resourceType(req.getResourceType())
                .resourceId(req.getResourceId())
                .correlationId(req.getCorrelationId())
                .clientIp(req.getClientIp())
                .actionSummary(sanitizedSummary)
                .detailsJson(sanitizedDetails)
                .outcome(req.getOutcome() != null ? req.getOutcome() : GovernanceOutcome.SUCCESS)
                .justification(sanitizedJustification)
                .isImmutable(true)
                .legalHold(Boolean.TRUE.equals(req.getLegalHold()))
                .createdAt(now)
                .build();

        return auditLogRepository.save(entity);
    }

    public static String calculateRecordHash(
            long sequenceNumber,
            String previousHash,
            String eventType,
            String severity,
            String actorEmail,
            String companyId,
            String resourceType,
            String resourceId,
            String actionSummary,
            String outcome,
            LocalDateTime createdAt
    ) {
        String canonical = String.join("|",
                String.valueOf(sequenceNumber),
                previousHash != null ? previousHash : GENESIS_HASH,
                eventType != null ? eventType : "",
                severity != null ? severity : "",
                actorEmail != null ? actorEmail : "",
                companyId != null ? companyId : "",
                resourceType != null ? resourceType : "",
                resourceId != null ? resourceId : "",
                actionSummary != null ? actionSummary : "",
                outcome != null ? outcome : "",
                createdAt != null ? createdAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : ""
        );

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 digest algorithm not available", e);
        }
    }

    @Transactional(readOnly = true)
    public Page<GovernanceAuditLogDto> searchAuditLogs(
            UserPrincipal principal,
            Long companyId,
            GovernanceAuditSearchRequest request
    ) {
        boolean isSuperAdmin = isSuperAdmin(principal);
        Long targetCompanyId = resolveCompanyId(principal, companyId);

        int page = request.getPage() != null && request.getPage() >= 0 ? request.getPage() : 0;
        int size = request.getSize() != null && request.getSize() > 0 ? Math.min(request.getSize(), 100) : 20;
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        return auditLogRepository.searchAuditLogs(
                isSuperAdmin,
                targetCompanyId,
                request.getEventType(),
                request.getSeverity(),
                request.getOutcome(),
                request.getResourceType(),
                request.getFrom(),
                request.getTo(),
                request.getQuery(),
                pageable
        ).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public GovernanceAuditLogDto getAuditLogById(UserPrincipal principal, Long id) {
        IntegrationGovernanceAuditLog log = auditLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Governance audit log not found: " + id));

        boolean isSuperAdmin = isSuperAdmin(principal);
        Long userCompanyId = principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
        if (!isSuperAdmin && log.getCompanyId() != null && !log.getCompanyId().equals(userCompanyId)) {
            throw new AccessDeniedException("Unauthorized to access audit log for company: " + log.getCompanyId());
        }

        return toDto(log);
    }

    @Transactional
    public GovernanceAuditLogDto toggleLegalHold(UserPrincipal principal, Long id, boolean hold, String justification) {
        IntegrationGovernanceAuditLog log = auditLogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Governance audit log not found: " + id));

        boolean isSuperAdmin = isSuperAdmin(principal);
        Long userCompanyId = principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
        if (!isSuperAdmin && log.getCompanyId() != null && !log.getCompanyId().equals(userCompanyId)) {
            throw new AccessDeniedException("Unauthorized to modify legal hold for company: " + log.getCompanyId());
        }

        log.setLegalHold(hold);
        if (justification != null) {
            log.setJustification(IntegrationLogSanitizer.sanitize(justification));
        }

        IntegrationGovernanceAuditLog saved = auditLogRepository.save(log);
        return toDto(saved);
    }

    public GovernanceAuditLogDto toDto(IntegrationGovernanceAuditLog entity) {
        return GovernanceAuditLogDto.builder()
                .id(entity.getId())
                .sequenceNumber(entity.getSequenceNumber())
                .previousHash(entity.getPreviousHash())
                .recordHash(entity.getRecordHash())
                .eventType(entity.getEventType())
                .severity(entity.getSeverity())
                .actorUserId(entity.getActorUserId())
                .actorEmail(entity.getActorEmail())
                .actorRole(entity.getActorRole())
                .companyId(entity.getCompanyId())
                .scope(entity.getScope())
                .resourceType(entity.getResourceType())
                .resourceId(entity.getResourceId())
                .correlationId(entity.getCorrelationId())
                .clientIp(entity.getClientIp())
                .actionSummary(entity.getActionSummary())
                .detailsJson(entity.getDetailsJson())
                .outcome(entity.getOutcome())
                .justification(entity.getJustification())
                .isImmutable(entity.getIsImmutable())
                .legalHold(entity.getLegalHold())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private boolean isSuperAdmin(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null &&
                principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }

    private Long resolveCompanyId(UserPrincipal principal, Long requestedCompanyId) {
        if (isSuperAdmin(principal)) {
            return requestedCompanyId;
        }
        return principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
    }
}
