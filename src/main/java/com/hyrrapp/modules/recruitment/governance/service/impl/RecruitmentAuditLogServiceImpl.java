package com.hyrrapp.modules.recruitment.governance.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.recruitment.governance.dto.AuditIntegrityReportDto;
import com.hyrrapp.modules.recruitment.governance.dto.AuditSearchRequestDto;
import com.hyrrapp.modules.recruitment.governance.dto.RecruitmentAuditLogDto;
import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentAuditLog;
import com.hyrrapp.modules.recruitment.governance.enums.AuditActorType;
import com.hyrrapp.modules.recruitment.governance.enums.AuditDataClassification;
import com.hyrrapp.modules.recruitment.governance.repository.RecruitmentAuditLogRepository;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecruitmentAuditLogServiceImpl implements RecruitmentAuditLogService {

    public static final String GENESIS_HASH = "GENESIS";
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "secret", "token", "accesstoken", "refreshtoken",
            "authorization", "apikey", "credential", "creditcard", "cvv", "ssn"
    );

    private final RecruitmentAuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RecruitmentAuditLog recordAuditEvent(RecruitmentAuditLog entry) {
        if (entry.getEventRef() == null || entry.getEventRef().isBlank()) {
            entry.setEventRef(UUID.randomUUID().toString());
        }
        if (entry.getTimestamp() == null) {
            entry.setTimestamp(LocalDateTime.now());
        }
        if (entry.getDataClassification() == null) {
            entry.setDataClassification(AuditDataClassification.INTERNAL.name());
        }

        // 1. Resolve Hash Chain Previous Link for Tenant
        Long tenantId = entry.getTenantId() != null ? entry.getTenantId() : 0L;
        Optional<RecruitmentAuditLog> lastLogOpt = auditLogRepository.findTopByTenantIdOrderByIdDesc(tenantId);
        String previousHash = lastLogOpt.map(RecruitmentAuditLog::getIntegrityHash).orElse(GENESIS_HASH);
        entry.setPreviousHash(previousHash);

        // 2. Compute SHA-256 Hash Chained Digest
        String integrityHash = calculateHash(entry, previousHash);
        entry.setIntegrityHash(integrityHash);

        // 3. Save immutable audit record
        RecruitmentAuditLog saved = auditLogRepository.save(entry);
        if (saved == null) {
            saved = entry;
        }
        log.debug("Persisted audit event [{}] for tenant [{}] resource [{}:{}] with hash [{}]",
                saved.getEventRef(), tenantId, saved.getResourceType(), saved.getResourceId(), integrityHash);
        return saved;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RecruitmentAuditLog logEvent(
            Long tenantId,
            String eventType,
            AuditActorType actorType,
            Long actorId,
            String actorEmail,
            String resourceType,
            Long resourceId,
            String action,
            String outcome,
            AuditDataClassification classification,
            String details,
            Map<String, Object> metadata,
            String correlationId) {

        String sanitizedJson = sanitizeAndSerializeMetadata(metadata);

        RecruitmentAuditLog entry = RecruitmentAuditLog.builder()
                .eventRef(UUID.randomUUID().toString())
                .eventType(eventType)
                .actorType(actorType != null ? actorType.name() : AuditActorType.SYSTEM.name())
                .actorId(actorId)
                .actorEmail(actorEmail != null ? actorEmail : "system@hyrrapp.internal")
                .serviceIdentity("hyrrapp-recruitment")
                .tenantId(tenantId != null ? tenantId : 0L)
                .resourceType(resourceType)
                .resourceId(resourceId != null ? resourceId : 0L)
                .action(action)
                .outcome(outcome != null ? outcome : "SUCCESS")
                .dataClassification(classification != null ? classification.name() : AuditDataClassification.INTERNAL.name())
                .details(details)
                .sanitizedMetadata(sanitizedJson)
                .correlationId(correlationId)
                .timestamp(LocalDateTime.now())
                .build();

        return recordAuditEvent(entry);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecruitmentAuditLogDto> searchAuditLogs(Long tenantId, AuditSearchRequestDto request, Pageable pageable) {
        String eventType = request != null ? request.getEventType() : null;
        String resourceType = request != null ? request.getResourceType() : null;
        String actorEmail = request != null ? request.getActorEmail() : null;
        LocalDateTime start = request != null ? request.getStartDate() : null;
        LocalDateTime end = request != null ? request.getEndDate() : null;

        return auditLogRepository.searchAuditLogs(tenantId, eventType, resourceType, actorEmail, start, end, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentAuditLogDto> getResourceTimeline(Long tenantId, String resourceType, Long resourceId) {
        return auditLogRepository.findByTenantIdAndResourceTypeAndResourceIdOrderByTimestampDesc(tenantId, resourceType, resourceId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AuditIntegrityReportDto verifyAuditChainIntegrity(Long tenantId) {
        List<RecruitmentAuditLog> logs = auditLogRepository.findByTenantIdOrderByIdAsc(tenantId);
        long total = logs.size();
        long broken = 0;
        List<String> corruptedEventRefs = new ArrayList<>();
        String expectedPreviousHash = GENESIS_HASH;
        String headHash = null;

        for (RecruitmentAuditLog logEntry : logs) {
            boolean validLink = true;

            // Check previous hash link
            if (!Objects.equals(expectedPreviousHash, logEntry.getPreviousHash())) {
                validLink = false;
            }

            // Recalculate digest
            String expectedDigest = calculateHash(logEntry, logEntry.getPreviousHash());
            if (!Objects.equals(expectedDigest, logEntry.getIntegrityHash())) {
                validLink = false;
            }

            if (!validLink) {
                broken++;
                corruptedEventRefs.add(logEntry.getEventRef());
            }

            expectedPreviousHash = logEntry.getIntegrityHash();
            headHash = logEntry.getIntegrityHash();
        }

        return AuditIntegrityReportDto.builder()
                .tenantId(tenantId)
                .valid(broken == 0)
                .totalRecordsEvaluated(total)
                .brokenLinksCount(broken)
                .corruptedEventRefs(corruptedEventRefs)
                .headHash(headHash)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    public String calculateHash(RecruitmentAuditLog entry, String prevHash) {
        String base = String.format("%s:%s:%s:%s:%d:%s:%s:%s",
                entry.getEventRef(),
                entry.getActorEmail(),
                entry.getAction(),
                entry.getResourceType(),
                entry.getResourceId(),
                entry.getOutcome(),
                entry.getTimestamp() != null ? entry.getTimestamp().toString() : "",
                prevHash != null ? prevHash : GENESIS_HASH);

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedHash = digest.digest(base.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : encodedHash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    private String sanitizeAndSerializeMetadata(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return "{}";
        }
        Map<String, Object> sanitized = new HashMap<>();
        for (Map.Entry<String, Object> entry : metadata.entrySet()) {
            String key = entry.getKey();
            if (isSensitiveKey(key)) {
                sanitized.put(key, "[REDACTED]");
            } else {
                sanitized.put(key, entry.getValue());
            }
        }
        try {
            return objectMapper.writeValueAsString(sanitized);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize sanitized metadata map: {}", e.getMessage());
            return "{}";
        }
    }

    private boolean isSensitiveKey(String key) {
        if (key == null) return false;
        String lower = key.toLowerCase();
        return SENSITIVE_KEYS.stream().anyMatch(lower::contains);
    }

    private RecruitmentAuditLogDto toDto(RecruitmentAuditLog entity) {
        return RecruitmentAuditLogDto.builder()
                .id(entity.getId())
                .eventRef(entity.getEventRef())
                .eventType(entity.getEventType())
                .actorType(entity.getActorType())
                .actorId(entity.getActorId())
                .actorEmail(entity.getActorEmail())
                .serviceIdentity(entity.getServiceIdentity())
                .tenantId(entity.getTenantId())
                .resourceType(entity.getResourceType())
                .resourceId(entity.getResourceId())
                .action(entity.getAction())
                .outcome(entity.getOutcome())
                .dataClassification(entity.getDataClassification())
                .details(entity.getDetails())
                .sanitizedMetadata(entity.getSanitizedMetadata())
                .ipAddress(entity.getIpAddress())
                .correlationId(entity.getCorrelationId())
                .traceId(entity.getTraceId())
                .integrityHash(entity.getIntegrityHash())
                .previousHash(entity.getPreviousHash())
                .timestamp(entity.getTimestamp())
                .build();
    }
}

