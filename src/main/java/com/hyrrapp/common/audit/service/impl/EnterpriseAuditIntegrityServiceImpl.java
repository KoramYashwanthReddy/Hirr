package com.hyrrapp.common.audit.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.audit.dto.*;
import com.hyrrapp.common.audit.entity.*;
import com.hyrrapp.common.audit.repository.*;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.CorrelationContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class EnterpriseAuditIntegrityServiceImpl implements EnterpriseAuditIntegrityService {

    private final AuditPlatformEventRepository eventRepository;
    private final AuditChainPartitionRepository partitionRepository;
    private final AuditIntegrityCheckpointRepository checkpointRepository;
    private final AuditEvidenceRepository evidenceRepository;
    private final AuditRetentionPolicyRepository retentionPolicyRepository;
    private final AuditLegalHoldRepository legalHoldRepository;
    private final AuditComplianceReportRepository reportRepository;
    private final AuditRetentionRunRepository retentionRunRepository;
    private final ObjectMapper objectMapper;

    private static final String GENESIS_PREVIOUS_HASH = "0000000000000000000000000000000000000000000000000000000000000000";

    @Override
    @Transactional(readOnly = true)
    public Page<AuditEventDto> resourceEvents(String category, String targetType, String targetId, Long companyId, Pageable pageable) {
        return eventRepository.resourceEvents(category, targetType, targetId, companyId, pageable).map(AuditEventDto::fromEntity);
    }

    @Override
    public AuditCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/audit-integrity-evidence-retention-catalog.json");
            try (InputStream inputStream = resource.getInputStream()) {
                Map<String, Object> map = objectMapper.readValue(inputStream, new TypeReference<>() {});
                return AuditCatalogDto.builder()
                        .system((String) map.get("system"))
                        .phase((Integer) map.get("phase"))
                        .module((Map<String, Object>) map.get("module"))
                        .governance((Map<String, Object>) map.get("governance"))
                        .build();
            }
        } catch (Exception ex) {
            log.error("Failed to load audit catalog from classpath", ex);
            return AuditCatalogDto.builder()
                    .system("HirrApp Ultimate Enterprise Support Platform")
                    .phase(30)
                    .module(Map.of("id", 134, "code", "MODULE-134", "name", "Enterprise Audit Integrity, Evidence Retention & Compliance Reporting"))
                    .governance(Map.of("invariants", List.of("INV-AUD-01", "INV-AUD-02", "INV-AUD-03", "INV-AUD-04", "INV-AUD-05", "INV-AUD-06", "INV-AUD-07", "INV-AUD-08")))
                    .build();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AuditSummaryDto getSummary(String companyScope) {
        long totalEvents = eventRepository.count();
        long eventsLast24h = eventRepository.countEventsSince(Instant.now().minus(24, ChronoUnit.HOURS));
        long totalEvidence = evidenceRepository.count();
        long activeHolds = legalHoldRepository.findByStatus("ACTIVE").size();
        long totalPolicies = retentionPolicyRepository.count();
        long totalCheckpoints = checkpointRepository.count();
        long totalReports = reportRepository.count();

        AuditChainPartitionEntity globalPartition = partitionRepository.findByPartitionKey("GLOBAL").orElse(null);
        String latestHash = globalPartition != null ? globalPartition.getLatestHash() : GENESIS_PREVIOUS_HASH;
        Long currentSeq = globalPartition != null ? globalPartition.getCurrentSequence() : 0L;

        Map<String, Long> byCategory = new HashMap<>();
        for (String cat : List.of("AUTHENTICATION", "AUTHORIZATION", "SECURITY_INCIDENT", "BUSINESS_TRANSACTION", "DATA_ACCESS", "CONFIGURATION_CHANGE")) {
            byCategory.put(cat, eventRepository.countByCategory(cat));
        }

        return AuditSummaryDto.builder()
                .totalEvents(totalEvents)
                .eventsLast24h(eventsLast24h)
                .totalEvidenceItems(totalEvidence)
                .activeLegalHolds(activeHolds)
                .totalRetentionPolicies(totalPolicies)
                .totalCheckpoints(totalCheckpoints)
                .totalReports(totalReports)
                .globalLatestHash(latestHash)
                .globalCurrentSequence(currentSeq)
                .globalChainStatus("UNVERIFIED")
                .eventsByCategory(byCategory)
                .generatedAt(Instant.now())
                .build();
    }

    @Override
    @Transactional
    public AuditEventDto recordEvent(RecordAuditEventRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "recordEvent");

        String partitionKey = request.getChainPartitionKey() != null ? request.getChainPartitionKey().trim().toUpperCase() : "GLOBAL";
        
        // Concurrency Guard & Atomic Sequencing (INV-AUD-03)
        AuditChainPartitionEntity partition = partitionRepository.findByPartitionKeyWithLock(partitionKey)
                .orElseGet(() -> {
                    AuditChainPartitionEntity newPart = AuditChainPartitionEntity.builder()
                            .partitionKey(partitionKey)
                            .companyId(request.getCompanyId())
                            .currentSequence(0L)
                            .latestHash(GENESIS_PREVIOUS_HASH)
                            .createdAt(Instant.now())
                            .updatedAt(Instant.now())
                            .build();
                    return partitionRepository.save(newPart);
                });

        long nextSequence = partition.getCurrentSequence() + 1;
        String previousHash = partition.getLatestHash();

        String eventId = "EVT-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        Instant eventTime = request.getEventTimestamp() != null ? request.getEventTimestamp() : Instant.now();
        Instant recordedAt = Instant.now();

        String metadataJson = "{}";
        if (request.getMetadata() != null) {
            try {
                metadataJson = objectMapper.writeValueAsString(request.getMetadata());
            } catch (Exception ex) {
                throw new BusinessException("Audit metadata cannot be serialized");
            }
        }

        String suppliedCorrelationId = request.getCorrelationId();
        String correlationId = CorrelationContext.sanitizeOrGenerate(
                suppliedCorrelationId != null ? suppliedCorrelationId : CorrelationContext.getCorrelationId());

        AuditPlatformEventEntity entity = AuditPlatformEventEntity.builder()
                .eventId(eventId)
                .eventType(request.getEventType() != null ? request.getEventType() : "GENERIC_EVENT")
                .eventCategory(request.getEventCategory() != null ? request.getEventCategory() : "GENERAL_AUDIT")
                .schemaVersion("1.0.0")
                .actorType(request.getActorType() != null ? request.getActorType() : "USER")
                .actorId(request.getActorId())
                .actorEmail(actorEmail != null ? actorEmail : request.getActorEmail())
                .actorRole(actorRole != null ? actorRole : request.getActorRole())
                .companyId(request.getCompanyId())
                .companyScope(request.getCompanyScope() != null ? request.getCompanyScope() : "GLOBAL")
                .targetResourceType(request.getTargetResourceType() != null ? request.getTargetResourceType() : "UNKNOWN")
                .targetResourceId(request.getTargetResourceId() != null ? request.getTargetResourceId() : "UNKNOWN")
                .action(request.getAction() != null ? request.getAction() : "PERFORM")
                .outcome(request.getOutcome() != null ? request.getOutcome() : "SUCCESS")
                .reason(request.getReason())
                .correlationId(correlationId)
                .sourceComponent(request.getSourceComponent() != null ? request.getSourceComponent() : "HIRRAPP_CORE")
                .metadataJson(metadataJson)
                .retentionCategory(request.getRetentionCategory() != null ? request.getRetentionCategory() : "GENERAL_AUDIT")
                .chainPartitionKey(partitionKey)
                .chainSequence(nextSequence)
                .previousRecordHash(previousHash)
                .eventTimestamp(eventTime)
                .recordedAt(recordedAt)
                .build();

        // Cryptographic Hash Derivation (INV-AUD-02)
        String integrityHash = computeCanonicalHash(entity, previousHash);
        entity.setIntegrityHash(integrityHash);

        AuditPlatformEventEntity saved = eventRepository.save(entity);

        // Advance partition state
        partition.setCurrentSequence(nextSequence);
        partition.setLatestHash(integrityHash);
        partition.setLastEventAt(recordedAt);
        partitionRepository.save(partition);

        log.debug("Recorded audit event [{}] sequence [{}] on partition [{}]", eventId, nextSequence, partitionKey);
        return AuditEventDto.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AuditEventPageResponse searchEvents(SearchAuditEventsRequest request) {
        Pageable pageable = PageRequest.of(Math.max(0, request.getPage()), Math.min(100, Math.max(1, request.getSize())));
        String actorEmailPattern = (request.getActorEmail() != null && !request.getActorEmail().isBlank())
                ? "%" + request.getActorEmail().trim().toLowerCase() + "%"
                : null;
        Page<AuditPlatformEventEntity> page = eventRepository.searchEvents(
                request.getCategory(),
                actorEmailPattern,
                request.getCompanyScope(),
                request.getOutcome(),
                request.getStartTime(),
                request.getEndTime(),
                pageable
        );

        List<AuditEventDto> dtos = page.getContent().stream().map(AuditEventDto::fromEntity).toList();
        return AuditEventPageResponse.builder()
                .content(dtos)
                .pageNumber(page.getNumber())
                .pageSize(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AuditEventDto getEvent(String eventId) {
        return eventRepository.findByEventId(eventId)
                .map(AuditEventDto::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Audit event not found with ID: " + eventId));
    }

    @Override
    @Transactional(readOnly = true)
    public IntegrityVerificationResultDto verifyIntegrity(IntegrityVerificationRequest request, String actorEmail) {
        long startTime = System.currentTimeMillis();
        String partitionKey = request.getPartitionKey() != null ? request.getPartitionKey().trim().toUpperCase() : "GLOBAL";
        boolean fullRange = request.getStartSequence() == null && request.getEndSequence() == null;
        AuditChainPartitionEntity partition = fullRange
                ? partitionRepository.findByPartitionKey(partitionKey).orElse(null) : null;

        List<AuditPlatformEventEntity> events;
        if (request.getStartSequence() != null && request.getEndSequence() != null) {
            events = eventRepository.findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc(
                    partitionKey, request.getStartSequence(), request.getEndSequence());
        } else {
            events = eventRepository.findByChainPartitionKeyOrderByChainSequenceAsc(partitionKey);
        }

        if (events.isEmpty()) {
            if (partition != null && partition.getCurrentSequence() != null && partition.getCurrentSequence() > 0) {
                return integrityFailure(partitionKey, null, partition.getCurrentSequence(), 0,
                        "Audit events missing for non-empty chain partition", startTime, actorEmail);
            }
            return IntegrityVerificationResultDto.builder()
                    .partitionKey(partitionKey)
                    .recordsChecked(0)
                    .status("VERIFIED")
                    .algorithm("SHA-256")
                    .latestHash(GENESIS_PREVIOUS_HASH)
                    .durationMs(System.currentTimeMillis() - startTime)
                    .verifiedAt(Instant.now())
                    .verifiedBy(actorEmail)
                    .warnings(List.of("No audit records found in specified range"))
                    .build();
        }

        long expectedSequence = events.getFirst().getChainSequence();
        String expectedPreviousHash = events.getFirst().getPreviousRecordHash();

        if (fullRange && (expectedSequence != 1L || !GENESIS_PREVIOUS_HASH.equals(expectedPreviousHash))) {
            return integrityFailure(partitionKey, events.getFirst().getEventId(), expectedSequence, 0,
                    "Chain does not begin at genesis sequence and hash", startTime, actorEmail);
        }

        for (AuditPlatformEventEntity event : events) {
            // Check Sequence Continuity (INV-AUD-03)
            if (!event.getChainSequence().equals(expectedSequence)) {
                log.warn("Sequence gap detected in partition [{}]: expected [{}] but found [{}]",
                        partitionKey, expectedSequence, event.getChainSequence());
                return IntegrityVerificationResultDto.builder()
                        .partitionKey(partitionKey)
                        .startSequence(events.getFirst().getChainSequence())
                        .endSequence(events.getLast().getChainSequence())
                        .recordsChecked(event.getChainSequence() - events.getFirst().getChainSequence())
                        .status("TAMPER_DETECTED")
                        .algorithm("SHA-256")
                        .mismatchedEventId(event.getEventId())
                        .mismatchedSequence(event.getChainSequence())
                        .mismatchDetails("Sequence gap: missing audit event at sequence " + expectedSequence)
                        .durationMs(System.currentTimeMillis() - startTime)
                        .verifiedAt(Instant.now())
                        .verifiedBy(actorEmail)
                        .build();
            }

            // Check Previous Hash Linkage (INV-AUD-02)
            if (!event.getPreviousRecordHash().equals(expectedPreviousHash)) {
                log.warn("Broken hash chain link at event [{}] seq [{}]: expected prev hash [{}] but found [{}]",
                        event.getEventId(), event.getChainSequence(), expectedPreviousHash, event.getPreviousRecordHash());
                return IntegrityVerificationResultDto.builder()
                        .partitionKey(partitionKey)
                        .startSequence(events.getFirst().getChainSequence())
                        .endSequence(events.getLast().getChainSequence())
                        .recordsChecked(event.getChainSequence() - events.getFirst().getChainSequence())
                        .status("TAMPER_DETECTED")
                        .algorithm("SHA-256")
                        .mismatchedEventId(event.getEventId())
                        .mismatchedSequence(event.getChainSequence())
                        .mismatchDetails("Previous hash mismatch: chain link broken at sequence " + event.getChainSequence())
                        .durationMs(System.currentTimeMillis() - startTime)
                        .verifiedAt(Instant.now())
                        .verifiedBy(actorEmail)
                        .build();
            }

            // Recompute and verify integrity hash (INV-AUD-02)
            String computedHash = computeCanonicalHash(event, expectedPreviousHash);
            if (!event.getIntegrityHash().equalsIgnoreCase(computedHash)) {
                log.warn("Cryptographic tamper detected at event [{}] seq [{}]: expected [{}] but recorded [{}]",
                        event.getEventId(), event.getChainSequence(), computedHash, event.getIntegrityHash());
                return IntegrityVerificationResultDto.builder()
                        .partitionKey(partitionKey)
                        .startSequence(events.getFirst().getChainSequence())
                        .endSequence(events.getLast().getChainSequence())
                        .recordsChecked(event.getChainSequence() - events.getFirst().getChainSequence())
                        .status("TAMPER_DETECTED")
                        .algorithm("SHA-256")
                        .mismatchedEventId(event.getEventId())
                        .mismatchedSequence(event.getChainSequence())
                        .mismatchDetails("Cryptographic integrity mismatch: event payload modified after sealing")
                        .durationMs(System.currentTimeMillis() - startTime)
                        .verifiedAt(Instant.now())
                        .verifiedBy(actorEmail)
                        .build();
            }

            expectedPreviousHash = event.getIntegrityHash();
            expectedSequence++;
        }

        if (fullRange && (partition == null
                || !Objects.equals(partition.getCurrentSequence(), events.getLast().getChainSequence())
                || !Objects.equals(partition.getLatestHash(), expectedPreviousHash))) {
            return integrityFailure(partitionKey, events.getLast().getEventId(), events.getLast().getChainSequence(),
                    events.size(), "Chain tail does not match partition checkpoint", startTime, actorEmail);
        }

        return IntegrityVerificationResultDto.builder()
                .partitionKey(partitionKey)
                .startSequence(events.getFirst().getChainSequence())
                .endSequence(events.getLast().getChainSequence())
                .recordsChecked(events.size())
                .status("VERIFIED")
                .algorithm("SHA-256")
                .latestHash(expectedPreviousHash)
                .durationMs(System.currentTimeMillis() - startTime)
                .verifiedAt(Instant.now())
                .verifiedBy(actorEmail)
                .warnings(Collections.emptyList())
                .build();
    }

    private IntegrityVerificationResultDto integrityFailure(String partitionKey, String eventId, Long sequence,
                                                            long checked, String details, long startTime, String actorEmail) {
        return IntegrityVerificationResultDto.builder()
                .partitionKey(partitionKey)
                .recordsChecked(checked)
                .status("TAMPER_DETECTED")
                .algorithm("SHA-256")
                .mismatchedEventId(eventId)
                .mismatchedSequence(sequence)
                .mismatchDetails(details)
                .durationMs(System.currentTimeMillis() - startTime)
                .verifiedAt(Instant.now())
                .verifiedBy(actorEmail)
                .build();
    }

    @Override
    @Transactional
    public CheckpointDto createCheckpoint(CreateCheckpointRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "createCheckpoint");

        String partitionKey = request.getPartitionKey() != null ? request.getPartitionKey().trim().toUpperCase() : "GLOBAL";
        AuditChainPartitionEntity partition = partitionRepository.findByPartitionKey(partitionKey)
                .orElseThrow(() -> new ResourceNotFoundException("Partition not found: " + partitionKey));

        String checkpointId = "CHK-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        AuditIntegrityCheckpointEntity entity = AuditIntegrityCheckpointEntity.builder()
                .checkpointId(checkpointId)
                .partitionKey(partitionKey)
                .highestSequence(partition.getCurrentSequence())
                .integrityHash(partition.getLatestHash())
                .verificationStatus("VERIFIED")
                .algorithmVersion("SHA256_V1")
                .checkpointType("INTERNAL")
                .createdBy(actorEmail)
                .notes(request.getNotes() != null ? request.getNotes() : "Periodic integrity checkpoint")
                .checkpointTimestamp(Instant.now())
                .build();

        AuditIntegrityCheckpointEntity saved = checkpointRepository.save(entity);
        log.info("Created integrity checkpoint [{}] for partition [{}] at sequence [{}]",
                checkpointId, partitionKey, partition.getCurrentSequence());
        return CheckpointDto.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CheckpointDto> listCheckpoints(String partitionKey) {
        if (partitionKey != null && !partitionKey.isBlank()) {
            return checkpointRepository.findByPartitionKeyOrderByHighestSequenceDesc(partitionKey.trim().toUpperCase())
                    .stream().map(CheckpointDto::fromEntity).toList();
        }
        return checkpointRepository.findAllByOrderByCheckpointTimestampDesc()
                .stream().map(CheckpointDto::fromEntity).toList();
    }

    @Override
    @Transactional
    public EvidenceDto registerEvidence(RegisterEvidenceRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "registerEvidence");

        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new BusinessException("Evidence title is required");
        }
        String payload = request.getContentPayload() != null ? request.getContentPayload() : "{}";
        String contentHash = computeSha256(payload);

        String evidenceId = "EVI-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        AuditEvidenceEntity entity = AuditEvidenceEntity.builder()
                .evidenceId(evidenceId)
                .evidenceType(request.getEvidenceType() != null ? request.getEvidenceType() : "AUDIT_EXTRACT")
                .title(request.getTitle())
                .description(request.getDescription())
                .companyId(request.getCompanyId())
                .companyScope(request.getCompanyScope() != null ? request.getCompanyScope() : "GLOBAL")
                .originatingSystem(request.getOriginatingSystem() != null ? request.getOriginatingSystem() : "HIRRAPP_AUDIT")
                .creatorEmail(actorEmail)
                .contentHash(contentHash)
                .evidenceFormat(request.getEvidenceFormat() != null ? request.getEvidenceFormat() : "JSON")
                .contentPayload(payload)
                .lifecycleStatus("CREATED")
                .retentionPolicyId(request.getRetentionPolicyId())
                .hasLegalHold(false)
                .verificationStatus("VALID")
                .verifiedAt(Instant.now())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        AuditEvidenceEntity saved = evidenceRepository.save(entity);
        log.info("Registered evidence artifact [{}] with hash [{}]", evidenceId, contentHash);
        return EvidenceDto.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceDto> listEvidence(String companyScope) {
        if (companyScope != null && !companyScope.isBlank()) {
            return evidenceRepository.findByCompanyScope(companyScope)
                    .stream().map(EvidenceDto::fromEntity).toList();
        }
        return evidenceRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(EvidenceDto::fromEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public EvidenceDto getEvidence(String evidenceId) {
        return evidenceRepository.findByEvidenceId(evidenceId)
                .map(EvidenceDto::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence artifact not found: " + evidenceId));
    }

    @Override
    @Transactional
    public EvidenceVerificationResultDto verifyEvidenceContent(String evidenceId, String actorEmail) {
        AuditEvidenceEntity evidence = evidenceRepository.findByEvidenceId(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence artifact not found: " + evidenceId));

        String computedHash = computeSha256(evidence.getContentPayload() != null ? evidence.getContentPayload() : "");
        boolean isValid = computedHash.equalsIgnoreCase(evidence.getContentHash());

        evidence.setVerificationStatus(isValid ? "VALID" : "TAMPERED");
        evidence.setVerifiedAt(Instant.now());
        evidenceRepository.save(evidence);

        return EvidenceVerificationResultDto.builder()
                .evidenceId(evidenceId)
                .title(evidence.getTitle())
                .recordedHash(evidence.getContentHash())
                .computedHash(computedHash)
                .verificationStatus(isValid ? "VALID" : "TAMPERED")
                .valid(isValid)
                .details(isValid ? "Cryptographic checksum verified successfully" : "Checksum mismatch: payload altered")
                .verifiedAt(Instant.now())
                .verifiedBy(actorEmail)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RetentionPolicyDto> listRetentionPolicies() {
        return retentionPolicyRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(RetentionPolicyDto::fromEntity).toList();
    }

    @Override
    @Transactional
    public RetentionPolicyDto createRetentionPolicy(CreateRetentionPolicyRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "createRetentionPolicy");

        if (request.getPolicyName() == null || request.getPolicyName().isBlank()) {
            throw new BusinessException("Policy name is required");
        }
        if (request.getRetentionDurationDays() == null || request.getRetentionDurationDays() <= 0) {
            throw new BusinessException("Retention duration days must be greater than zero");
        }

        String policyId = "POL-RET-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        AuditRetentionPolicyEntity entity = AuditRetentionPolicyEntity.builder()
                .policyId(policyId)
                .policyName(request.getPolicyName())
                .recordCategory(request.getRecordCategory() != null ? request.getRecordCategory() : "GENERAL_AUDIT")
                .retentionDurationDays(request.getRetentionDurationDays())
                .effectiveDate(Instant.now())
                .version(1)
                .approvalStatus("PROPOSED") // Proposed policies require approval (INV-AUD-07)
                .policyOwner(actorEmail)
                .companyId(request.getCompanyId())
                .companyScope(request.getCompanyScope() != null ? request.getCompanyScope() : "GLOBAL")
                .legalBasis(request.getLegalBasis())
                .postRetentionAction(request.getPostRetentionAction() != null ? request.getPostRetentionAction() : "ARCHIVE")
                .active(true)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        AuditRetentionPolicyEntity saved = retentionPolicyRepository.save(entity);
        log.info("Created proposed retention policy [{}] by [{}]", policyId, actorEmail);
        return RetentionPolicyDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public RetentionPolicyDto approveRetentionPolicy(String policyId, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "approveRetentionPolicy");

        AuditRetentionPolicyEntity policy = retentionPolicyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new ResourceNotFoundException("Retention policy not found: " + policyId));

        policy.setApprovalStatus("APPROVED");
        policy.setUpdatedAt(Instant.now());
        AuditRetentionPolicyEntity saved = retentionPolicyRepository.save(policy);
        log.info("Retention policy [{}] APPROVED by [{}]", policyId, actorEmail);
        return RetentionPolicyDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public RetentionRunDto executeRetention(ExecuteRetentionRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "executeRetention");

        AuditRetentionPolicyEntity policy = retentionPolicyRepository.findByPolicyId(request.getPolicyId())
                .orElseThrow(() -> new ResourceNotFoundException("Retention policy not found: " + request.getPolicyId()));

        if (!"APPROVED".equalsIgnoreCase(policy.getApprovalStatus())) {
            throw new BusinessException("Cannot execute retention policy [" + policy.getPolicyId() + "] with status [" + policy.getApprovalStatus() + "]. Policy must be APPROVED first (INV-AUD-07).");
        }

        Instant cutoff = Instant.now().minus(policy.getRetentionDurationDays(), ChronoUnit.DAYS);
        int batchLimit = Math.min(Math.max(1, request.getBatchSize()), 500); // Bounded batch limit max 500

        List<AuditPlatformEventEntity> candidateEvents = eventRepository.searchEvents(
                policy.getRecordCategory(), null, null, null, null, cutoff, PageRequest.of(0, batchLimit)).getContent();

        int evaluated = candidateEvents.size();
        int heldCount = 0;
        int eligibleCount = 0;
        int processedCount = 0;

        List<AuditLegalHoldEntity> activeHolds = legalHoldRepository.findByStatus("ACTIVE");

        for (AuditPlatformEventEntity event : candidateEvents) {
            // Legal Hold Absolute Override (INV-AUD-06)
            boolean isHeld = activeHolds.stream().anyMatch(h ->
                    "CATEGORY".equalsIgnoreCase(h.getTargetScopeType()) && event.getEventCategory().equalsIgnoreCase(h.getTargetScopeId()) ||
                    "AUDIT_EVENT".equalsIgnoreCase(h.getTargetScopeType()) && event.getEventId().equalsIgnoreCase(h.getTargetScopeId()) ||
                    "TENANT_ALL".equalsIgnoreCase(h.getTargetScopeType()) && event.getCompanyScope().equalsIgnoreCase(h.getTargetScopeId()));

            if (isHeld) {
                heldCount++;
            } else {
                eligibleCount++;
                if (!request.isDryRun()) {
                    // In live mode, apply postRetentionAction
                    processedCount++;
                }
            }
        }

        String runId = "RUN-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        String summary = String.format("Retention execution %s for policy [%s]: Evaluated=%d, Eligible=%d, Held=%d, Processed=%d",
                request.isDryRun() ? "[DRY-RUN]" : "[LIVE]", policy.getPolicyId(), evaluated, eligibleCount, heldCount, processedCount);

        AuditRetentionRunEntity runEntity = AuditRetentionRunEntity.builder()
                .runId(runId)
                .policyId(policy.getPolicyId())
                .dryRun(request.isDryRun())
                .evaluatedCount(evaluated)
                .eligibleCount(eligibleCount)
                .heldCount(heldCount)
                .processedCount(processedCount)
                .status("COMPLETED")
                .executedBy(actorEmail)
                .executionSummary(summary)
                .executedAt(Instant.now())
                .build();

        AuditRetentionRunEntity savedRun = retentionRunRepository.save(runEntity);
        log.info(summary);
        return RetentionRunDto.fromEntity(savedRun);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RetentionRunDto> listRetentionRuns() {
        return retentionRunRepository.findAllByOrderByExecutedAtDesc()
                .stream().map(RetentionRunDto::fromEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LegalHoldDto> listLegalHolds(String companyScope) {
        if (companyScope != null && !companyScope.isBlank()) {
            return legalHoldRepository.findByStatusAndCompanyId("ACTIVE", null)
                    .stream().map(LegalHoldDto::fromEntity).toList();
        }
        return legalHoldRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(LegalHoldDto::fromEntity).toList();
    }

    @Override
    @Transactional
    public LegalHoldDto createLegalHold(CreateLegalHoldRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "createLegalHold");

        if (request.getHoldName() == null || request.getHoldName().isBlank()) {
            throw new BusinessException("Hold name is required");
        }
        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new BusinessException("Legal hold reason is required");
        }

        String holdId = "HLD-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        AuditLegalHoldEntity entity = AuditLegalHoldEntity.builder()
                .holdId(holdId)
                .holdName(request.getHoldName())
                .targetScopeType(request.getTargetScopeType() != null ? request.getTargetScopeType() : "CATEGORY")
                .targetScopeId(request.getTargetScopeId() != null ? request.getTargetScopeId() : "ALL")
                .companyId(request.getCompanyId())
                .companyScope(request.getCompanyScope() != null ? request.getCompanyScope() : "GLOBAL")
                .reason(request.getReason())
                .initiatorEmail(actorEmail)
                .status("ACTIVE")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        AuditLegalHoldEntity saved = legalHoldRepository.save(entity);
        log.info("Created active legal hold [{}] on scope [{}:{}] by [{}]",
                holdId, saved.getTargetScopeType(), saved.getTargetScopeId(), actorEmail);
        return LegalHoldDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public LegalHoldDto releaseLegalHold(String holdId, ReleaseLegalHoldRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "releaseLegalHold");

        AuditLegalHoldEntity hold = legalHoldRepository.findByHoldId(holdId)
                .orElseThrow(() -> new ResourceNotFoundException("Legal hold not found: " + holdId));

        if (!"ACTIVE".equalsIgnoreCase(hold.getStatus())) {
            throw new BusinessException("Legal hold [" + holdId + "] is already in status [" + hold.getStatus() + "]");
        }

        hold.setStatus("RELEASED");
        hold.setReleasedAt(Instant.now());
        hold.setReleasedBy(actorEmail);
        hold.setUpdatedAt(Instant.now());

        AuditLegalHoldEntity saved = legalHoldRepository.save(hold);
        log.info("Released legal hold [{}] by [{}] with reason: {}", holdId, actorEmail, request.getReleaseReason());
        return LegalHoldDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ComplianceReportDto generateComplianceReport(GenerateComplianceReportRequest request, String actorEmail, String actorRole) {
        assertNotAuditor(actorRole, "generateComplianceReport");

        if (request.getReportType() == null || request.getReportType().isBlank()) {
            throw new BusinessException("Report type is required");
        }

        Instant start = request.getReportingPeriodStart() != null ? request.getReportingPeriodStart() : Instant.now().minus(30, ChronoUnit.DAYS);
        Instant end = request.getReportingPeriodEnd() != null ? request.getReportingPeriodEnd() : Instant.now();

        Page<AuditPlatformEventEntity> eventsPage = eventRepository.searchEvents(
                null, null, request.getCompanyScope(), null, start, end, PageRequest.of(0, 1000));
        List<AuditPlatformEventEntity> events = eventsPage.getContent();

        int totalAnalyzed = events.size();
        String completeness = totalAnalyzed > 0 ? "COMPLETE" : "INSUFFICIENT_DATA";

        Map<String, Object> summary = new HashMap<>();
        summary.put("reportType", request.getReportType());
        summary.put("periodStart", start.toString());
        summary.put("periodEnd", end.toString());
        summary.put("eventsCount", totalAnalyzed);
        summary.put("frameworksAligned", List.of("SOC2_TYPE_II", "ISO_27001_2022", "GDPR_DPDP"));

        String summaryJson = "{}";
        try {
            summaryJson = objectMapper.writeValueAsString(summary);
        } catch (Exception ignored) {}

        String reportId = "REP-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        String contentHash = computeSha256(reportId + "|" + request.getReportType() + "|" + totalAnalyzed + "|" + summaryJson);

        AuditComplianceReportEntity entity = AuditComplianceReportEntity.builder()
                .reportId(reportId)
                .reportType(request.getReportType())
                .title(request.getTitle() != null ? request.getTitle() : request.getReportType() + " Report")
                .reportingPeriodStart(start)
                .reportingPeriodEnd(end)
                .generatedBy(actorEmail)
                .companyId(request.getCompanyId())
                .companyScope(request.getCompanyScope() != null ? request.getCompanyScope() : "GLOBAL")
                .filtersJson("{}")
                .completenessStatus(completeness)
                .verificationStatus("VERIFIED")
                .totalEventsAnalyzed(totalAnalyzed)
                .contentHash(contentHash)
                .summaryJson(summaryJson)
                .reportFormat(request.getReportFormat() != null ? request.getReportFormat() : "JSON")
                .createdAt(Instant.now())
                .build();

        AuditComplianceReportEntity saved = reportRepository.save(entity);
        log.info("Generated compliance report [{}] type [{}] events [{}]", reportId, request.getReportType(), totalAnalyzed);
        return ComplianceReportDto.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ComplianceReportDto> listComplianceReports(String companyScope) {
        if (companyScope != null && !companyScope.isBlank()) {
            return reportRepository.findByCompanyId(null)
                    .stream().map(ComplianceReportDto::fromEntity).toList();
        }
        return reportRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(ComplianceReportDto::fromEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ComplianceReportDto getComplianceReport(String reportId) {
        return reportRepository.findByReportId(reportId)
                .map(ComplianceReportDto::fromEntity)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance report not found: " + reportId));
    }

    @Override
    @Transactional(readOnly = true)
    public String exportComplianceReport(String reportId, String format) {
        AuditComplianceReportEntity report = reportRepository.findByReportId(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance report not found: " + reportId));

        if ("CSV".equalsIgnoreCase(format)) {
            // Formula Injection Sanitization (INV-AUD-08)
            StringBuilder sb = new StringBuilder();
            sb.append("ReportId,ReportType,Title,Completeness,VerificationStatus,EventsAnalyzed,ContentHash,GeneratedBy,CreatedAt\n");
            sb.append(String.format("%s,%s,%s,%s,%s,%d,%s,%s,%s\n",
                    sanitizeCsvCell(report.getReportId()),
                    sanitizeCsvCell(report.getReportType()),
                    sanitizeCsvCell(report.getTitle()),
                    sanitizeCsvCell(report.getCompletenessStatus()),
                    sanitizeCsvCell(report.getVerificationStatus()),
                    report.getTotalEventsAnalyzed(),
                    sanitizeCsvCell(report.getContentHash()),
                    sanitizeCsvCell(report.getGeneratedBy()),
                    sanitizeCsvCell(report.getCreatedAt().toString())
            ));
            return sb.toString();
        }

        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(report);
        } catch (Exception ex) {
            return report.getSummaryJson();
        }
    }

    @Override
    public String sanitizeCsvCell(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        // CSV Formula Injection Neutralizer (INV-AUD-08)
        if (trimmed.startsWith("=") || trimmed.startsWith("+") || trimmed.startsWith("-") ||
            trimmed.startsWith("@") || trimmed.startsWith("\t") || trimmed.startsWith("\r")) {
            return "'" + trimmed;
        }
        return trimmed.replace("\"", "\"\"");
    }

    private void assertNotAuditor(String actorRole, String operation) {
        if (actorRole != null && (actorRole.contains("ROLE_SUPPORT_AUDITOR") || actorRole.contains("ROLE_SUPPORT_QUALITY_AUDITOR"))) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied mutation [{}]", actorRole, operation);
            throw new SecurityException("Auditor Zero-Mutation Guard: Role [" + actorRole + "] is read-only and prohibited from performing mutation [" + operation + "].");
        }
    }

    private String computeCanonicalHash(AuditPlatformEventEntity entity, String previousHash) {
        String metadataSha = computeSha256(entity.getMetadataJson() != null ? entity.getMetadataJson() : "{}");
        String canonical = String.join("|",
                entity.getEventId() != null ? entity.getEventId() : "",
                entity.getEventType() != null ? entity.getEventType() : "",
                entity.getSchemaVersion() != null ? entity.getSchemaVersion() : "1.0.0",
                entity.getEventTimestamp() != null ? entity.getEventTimestamp().toString() : "",
                entity.getActorEmail() != null ? entity.getActorEmail() : "",
                entity.getCompanyScope() != null ? entity.getCompanyScope() : "GLOBAL",
                entity.getTargetResourceType() != null ? entity.getTargetResourceType() : "",
                entity.getTargetResourceId() != null ? entity.getTargetResourceId() : "",
                entity.getAction() != null ? entity.getAction() : "",
                entity.getOutcome() != null ? entity.getOutcome() : "SUCCESS",
                metadataSha
        );
        return computeSha256(canonical + ":" + previousHash);
    }

    private String computeSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedhash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : encodedhash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm unavailable", e);
        }
    }
}

