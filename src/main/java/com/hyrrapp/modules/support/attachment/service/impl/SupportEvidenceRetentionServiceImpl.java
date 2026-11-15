package com.hyrrapp.modules.support.attachment.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.attachment.dto.*;
import com.hyrrapp.modules.support.attachment.entity.SupportAttachmentEntity;
import com.hyrrapp.modules.support.attachment.entity.SupportAttachmentEvidenceEntity;
import com.hyrrapp.modules.support.attachment.entity.SupportRetentionPolicyEntity;
import com.hyrrapp.modules.support.attachment.repository.SupportAttachmentEvidenceRepository;
import com.hyrrapp.modules.support.attachment.repository.SupportAttachmentRepository;
import com.hyrrapp.modules.support.attachment.repository.SupportRetentionPolicyRepository;
import com.hyrrapp.modules.support.attachment.service.SupportEvidenceRetentionService;
import com.hyrrapp.modules.support.attachment.storage.SupportAttachmentStorageService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class SupportEvidenceRetentionServiceImpl implements SupportEvidenceRetentionService {

    private final ObjectMapper objectMapper;
    private final SupportAttachmentStorageService storageService;
    private final SupportAttachmentRepository attachmentRepository;
    private final SupportAttachmentEvidenceRepository evidenceRepository;
    private final SupportRetentionPolicyRepository policyRepository;
    private final SupportTicketService supportTicketService;

    // Fast in-memory state for low-latency lookups & test isolation
    private final Map<String, SupportRetentionPolicyDto> policiesById = new ConcurrentHashMap<>();
    private final Map<String, List<SupportAttachmentEvidenceDto>> evidenceByAttachment = new ConcurrentHashMap<>();
    private final Map<String, List<SupportAttachmentEvidenceDto>> evidenceByTicket = new ConcurrentHashMap<>();
    private final Map<String, SupportAttachmentDto> attachmentCache = new ConcurrentHashMap<>();
    private final AtomicLong evidenceSeq = new AtomicLong(1000);

    public SupportEvidenceRetentionServiceImpl(
            ObjectMapper objectMapper,
            SupportAttachmentStorageService storageService,
            @Autowired(required = false) SupportAttachmentRepository attachmentRepository,
            @Autowired(required = false) SupportAttachmentEvidenceRepository evidenceRepository,
            @Autowired(required = false) SupportRetentionPolicyRepository policyRepository,
            @Lazy SupportTicketService supportTicketService) {
        this.objectMapper = objectMapper;
        this.storageService = storageService;
        this.attachmentRepository = attachmentRepository;
        this.evidenceRepository = evidenceRepository;
        this.policyRepository = policyRepository;
        this.supportTicketService = supportTicketService;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-evidence-retention-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("seedPolicies")) {
                        for (JsonNode polNode : root.get("seedPolicies")) {
                            String polId = polNode.get("policyId").asText();
                            String name = polNode.get("name").asText();
                            String scope = polNode.has("scope") ? polNode.get("scope").asText() : "GLOBAL";
                            String compId = polNode.has("companyId") ? polNode.get("companyId").asText() : "GLOBAL";
                            String category = polNode.has("category") && !polNode.get("category").isNull() ? polNode.get("category").asText() : null;
                            int days = polNode.has("retentionDays") ? polNode.get("retentionDays").asInt() : 365;
                            String calcBasis = polNode.has("calculationBasis") ? polNode.get("calculationBasis").asText() : "CREATION_TIME";
                            String expiryAction = polNode.has("expiryAction") ? polNode.get("expiryAction").asText() : "SOFT_DELETE";
                            String status = polNode.has("status") ? polNode.get("status").asText() : "ACTIVE";

                            SupportRetentionPolicyDto dto = SupportRetentionPolicyDto.builder()
                                    .policyId(polId)
                                    .name(name)
                                    .description(polNode.has("description") ? polNode.get("description").asText() : name)
                                    .scope(scope)
                                    .companyId(compId)
                                    .category(category)
                                    .retentionDays(days)
                                    .calculationBasis(calcBasis)
                                    .expiryAction(expiryAction)
                                    .allowHoldOverride(true)
                                    .status(status)
                                    .version(1)
                                    .effectiveFrom(Instant.now())
                                    .createdAt(Instant.now())
                                    .updatedAt(Instant.now())
                                    .build();

                            policiesById.put(polId, dto);

                            if (policyRepository != null) {
                                try {
                                    if (policyRepository.findByPolicyId(polId).isEmpty()) {
                                        policyRepository.save(SupportRetentionPolicyEntity.builder()
                                                .policyId(polId)
                                                .name(name)
                                                .description(dto.getDescription())
                                                .scope(scope)
                                                .companyId(compId)
                                                .category(category)
                                                .retentionDays(days)
                                                .calculationBasis(calcBasis)
                                                .expiryAction(expiryAction)
                                                .allowHoldOverride(true)
                                                .status(status)
                                                .version(1)
                                                .effectiveFrom(dto.getEffectiveFrom())
                                                .build());
                                    }
                                } catch (Exception e) {
                                    log.debug("Policy DB seed skipped: {}", e.getMessage());
                                }
                            }
                        }
                    }
                }
            }
            log.info("Initialized SupportEvidenceRetentionService with {} policies", policiesById.size());
        } catch (Exception e) {
            log.warn("Failed to load support-evidence-retention-catalog.json: {}", e.getMessage());
        }
    }

    // =========================================================================
    // 1. Evidence Recording & History (Append-Only)
    // =========================================================================

    @Override
    @Transactional
    public void recordEvidence(SupportAttachmentEvidenceDto evidence) {
        if (evidence == null || evidence.getAttachmentId() == null) {
            return;
        }

        if (evidence.getEvidenceId() == null) {
            evidence.setEvidenceId("EVD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT));
        }
        if (evidence.getEventTimestamp() == null) {
            evidence.setEventTimestamp(Instant.now());
        }
        if (evidence.getCreatedAt() == null) {
            evidence.setCreatedAt(Instant.now());
        }
        if (evidence.getOutcome() == null) {
            evidence.setOutcome("SUCCESS");
        }

        // Cache in memory
        evidenceByAttachment.computeIfAbsent(evidence.getAttachmentId(), k -> new CopyOnWriteArrayList<>()).add(0, evidence);
        if (evidence.getTicketReference() != null) {
            evidenceByTicket.computeIfAbsent(evidence.getTicketReference().trim().toUpperCase(Locale.ROOT), k -> new CopyOnWriteArrayList<>()).add(0, evidence);
        }

        // Persist to DB if repository present
        if (evidenceRepository != null) {
            try {
                evidenceRepository.save(SupportAttachmentEvidenceEntity.builder()
                        .evidenceId(evidence.getEvidenceId())
                        .attachmentId(evidence.getAttachmentId())
                        .ticketReference(evidence.getTicketReference())
                        .contentVersion(evidence.getContentVersion() != null ? evidence.getContentVersion() : 1)
                        .eventType(evidence.getEventType())
                        .eventTimestamp(evidence.getEventTimestamp())
                        .actorType(evidence.getActorType() != null ? evidence.getActorType() : "SYSTEM")
                        .actorUserId(evidence.getActorUserId())
                        .actorEmail(evidence.getActorEmail())
                        .actorName(evidence.getActorName())
                        .actorRole(evidence.getActorRole())
                        .correlationId(evidence.getCorrelationId())
                        .reasonCode(evidence.getReasonCode())
                        .expectedChecksum(evidence.getExpectedChecksum())
                        .observedChecksum(evidence.getObservedChecksum())
                        .retentionPolicyId(evidence.getRetentionPolicyId())
                        .retentionDeadline(evidence.getRetentionDeadline())
                        .outcome(evidence.getOutcome())
                        .details(evidence.getDetails())
                        .build());
            } catch (Exception ex) {
                log.warn("Database save failed for attachment evidence event {}: {}", evidence.getEvidenceId(), ex.getMessage());
            }
        }
    }

    @Override
    public void registerAttachment(SupportAttachmentDto attachment) {
        if (attachment != null && attachment.getAttachmentId() != null) {
            attachmentCache.put(attachment.getAttachmentId(), attachment);
        }
    }

    @Override
    public List<SupportAttachmentEvidenceDto> getAttachmentEvidence(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Access to security evidence history is restricted to authorized support personnel");
        }

        SupportAttachmentDto att = findAttachment(attachmentId);
        validateTicketAccess(att.getTicketReference(), callerUserId, callerEmail, isSupportStaff, companyScope);

        // Fetch from memory or repository
        List<SupportAttachmentEvidenceDto> list = evidenceByAttachment.getOrDefault(attachmentId, Collections.emptyList());
        if (list.isEmpty() && evidenceRepository != null) {
            try {
                list = evidenceRepository.findByAttachmentIdOrderByEventTimestampDesc(attachmentId).stream()
                        .map(this::toEvidenceDto)
                        .toList();
            } catch (Exception ignored) {}
        }

        return list;
    }

    @Override
    public List<SupportAttachmentEvidenceDto> getTicketEvidence(
            String ticketReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Access to security evidence history is restricted to authorized support personnel");
        }

        validateTicketAccess(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);

        String normRef = ticketReference.trim().toUpperCase(Locale.ROOT);
        List<SupportAttachmentEvidenceDto> list = evidenceByTicket.getOrDefault(normRef, Collections.emptyList());
        if (list.isEmpty() && evidenceRepository != null) {
            try {
                list = evidenceRepository.findByTicketReferenceOrderByEventTimestampDesc(normRef).stream()
                        .map(this::toEvidenceDto)
                        .toList();
            } catch (Exception ignored) {}
        }

        return list;
    }

    // =========================================================================
    // 2. Cryptographic Content Integrity Verification (SHA-256)
    // =========================================================================

    @Override
    @Transactional
    public AttachmentIntegrityVerificationResponse verifyAttachmentIntegrity(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        SupportAttachmentDto att = findAttachment(attachmentId);
        validateTicketAccess(att.getTicketReference(), callerUserId, callerEmail, isSupportStaff, companyScope);

        String storageKey = resolveStorageKey(att);
        if (!storageService.exists(storageKey)) {
            recordEvidence(SupportAttachmentEvidenceDto.builder()
                    .attachmentId(attachmentId)
                    .ticketReference(att.getTicketReference())
                    .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                    .eventType("INTEGRITY_MISMATCH")
                    .actorType(isSupportStaff ? "AGENT" : "SYSTEM")
                    .actorUserId(callerUserId)
                    .actorEmail(callerEmail)
                    .expectedChecksum(att.getSha256Checksum())
                    .outcome("FAILURE")
                    .details("Storage object missing during integrity check")
                    .build());

            throw new ResourceNotFoundException("Attachment file not found in storage for key: " + storageKey);
        }

        byte[] content = storageService.retrieveAttachment(storageKey);
        String actualSha256 = storageService.calculateSha256(content);
        String expectedSha256 = att.getSha256Checksum();

        boolean match = expectedSha256 != null && expectedSha256.equalsIgnoreCase(actualSha256);

        if (match) {
            att.setIntegrityStatus("VERIFIED");
            att.setIntegrityVerifiedAt(Instant.now());
            updateAttachmentState(att);

            recordEvidence(SupportAttachmentEvidenceDto.builder()
                    .attachmentId(attachmentId)
                    .ticketReference(att.getTicketReference())
                    .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                    .eventType("INTEGRITY_VERIFIED")
                    .actorType(isSupportStaff ? "AGENT" : "SYSTEM")
                    .actorUserId(callerUserId)
                    .actorEmail(callerEmail)
                    .expectedChecksum(expectedSha256)
                    .observedChecksum(actualSha256)
                    .outcome("SUCCESS")
                    .details("Cryptographic SHA-256 digest verified successfully")
                    .build());

            return AttachmentIntegrityVerificationResponse.builder()
                    .attachmentId(attachmentId)
                    .ticketReference(att.getTicketReference())
                    .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                    .integrityStatus("VERIFIED")
                    .expectedSha256(expectedSha256)
                    .actualSha256(actualSha256)
                    .checksumMatches(true)
                    .verifiedAt(Instant.now())
                    .message("Attachment verified against expected SHA-256 checksum")
                    .build();
        } else {
            // Invariant: Integrity failure blocks ordinary download & does NOT overwrite expected checksum
            att.setIntegrityStatus("INTEGRITY_FAILED");
            att.setObservedChecksum(actualSha256);
            att.setStatus("INTEGRITY_FAILED");
            att.setCanDownload(false);
            updateAttachmentState(att);

            recordEvidence(SupportAttachmentEvidenceDto.builder()
                    .attachmentId(attachmentId)
                    .ticketReference(att.getTicketReference())
                    .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                    .eventType("INTEGRITY_MISMATCH")
                    .actorType(isSupportStaff ? "AGENT" : "SYSTEM")
                    .actorUserId(callerUserId)
                    .actorEmail(callerEmail)
                    .expectedChecksum(expectedSha256)
                    .observedChecksum(actualSha256)
                    .outcome("FAILURE")
                    .details(String.format("Integrity mismatch detected. Expected %s, observed %s", expectedSha256, actualSha256))
                    .build());

            log.warn("INTEGRITY MISMATCH for attachment {}: expected {}, observed {}", attachmentId, expectedSha256, actualSha256);

            return AttachmentIntegrityVerificationResponse.builder()
                    .attachmentId(attachmentId)
                    .ticketReference(att.getTicketReference())
                    .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                    .integrityStatus("INTEGRITY_FAILED")
                    .expectedSha256(expectedSha256)
                    .actualSha256(actualSha256)
                    .checksumMatches(false)
                    .verifiedAt(Instant.now())
                    .message("Integrity mismatch: file bytes do not match expected cryptographic digest")
                    .build();
        }
    }

    // =========================================================================
    // 3. Retention Policies Management & Resolution
    // =========================================================================

    @Override
    public List<SupportRetentionPolicyDto> listRetentionPolicies(String companyScope) {
        return policiesById.values().stream()
                .filter(p -> {
                    if (companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)) {
                        return true;
                    }
                    return "GLOBAL".equalsIgnoreCase(p.getScope()) || companyScope.equalsIgnoreCase(p.getCompanyId());
                })
                .sorted(Comparator.comparing(SupportRetentionPolicyDto::getPolicyId))
                .toList();
    }

    @Override
    public SupportRetentionPolicyDto getRetentionPolicy(String policyId, String companyScope) {
        SupportRetentionPolicyDto policy = policiesById.get(policyId);
        if (policy == null && policyRepository != null) {
            policy = policyRepository.findByPolicyId(policyId).map(this::toPolicyDto).orElse(null);
        }
        if (policy == null) {
            throw new ResourceNotFoundException("SupportRetentionPolicy", "id", policyId);
        }

        if (companyScope != null && !companyScope.isBlank() && !"GLOBAL".equalsIgnoreCase(companyScope)) {
            if ("COMPANY".equalsIgnoreCase(policy.getScope()) && !companyScope.equalsIgnoreCase(policy.getCompanyId())) {
                throw new ResourceNotFoundException("SupportRetentionPolicy", "id", policyId);
            }
        }

        return policy;
    }

    @Override
    @Transactional
    public SupportRetentionPolicyDto createRetentionPolicy(CreateRetentionPolicyRequest request, String companyScope) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            throw new BadRequestException("Retention policy name is required");
        }

        String scope = request.getScope() != null ? request.getScope().trim().toUpperCase(Locale.ROOT) : "GLOBAL";
        String targetCompanyId = "GLOBAL";
        if ("COMPANY".equalsIgnoreCase(scope)) {
            targetCompanyId = (companyScope != null && !companyScope.isBlank()) ? companyScope : request.getCompanyId();
            if (targetCompanyId == null || targetCompanyId.isBlank() || "GLOBAL".equalsIgnoreCase(targetCompanyId)) {
                throw new BadRequestException("Company ID is required for COMPANY-scoped retention policies");
            }
        }

        int days = request.getRetentionDays() != null ? request.getRetentionDays() : 365;
        if (days < 1 || days > 3650) {
            throw new BadRequestException("Retention duration must be between 1 and 3650 days");
        }

        String policyId = "POL-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);

        SupportRetentionPolicyDto dto = SupportRetentionPolicyDto.builder()
                .policyId(policyId)
                .name(request.getName().trim())
                .description(request.getDescription())
                .scope(scope)
                .companyId(targetCompanyId)
                .category(request.getCategory())
                .retentionDays(days)
                .calculationBasis(request.getCalculationBasis() != null ? request.getCalculationBasis() : "CREATION_TIME")
                .expiryAction(request.getExpiryAction() != null ? request.getExpiryAction() : "SOFT_DELETE")
                .allowHoldOverride(request.getAllowHoldOverride() != null ? request.getAllowHoldOverride() : true)
                .status("ACTIVE")
                .version(1)
                .effectiveFrom(Instant.now())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        policiesById.put(policyId, dto);

        if (policyRepository != null) {
            try {
                policyRepository.save(SupportRetentionPolicyEntity.builder()
                        .policyId(dto.getPolicyId())
                        .name(dto.getName())
                        .description(dto.getDescription())
                        .scope(dto.getScope())
                        .companyId(dto.getCompanyId())
                        .category(dto.getCategory())
                        .retentionDays(dto.getRetentionDays())
                        .calculationBasis(dto.getCalculationBasis())
                        .expiryAction(dto.getExpiryAction())
                        .allowHoldOverride(dto.getAllowHoldOverride())
                        .status(dto.getStatus())
                        .version(dto.getVersion())
                        .effectiveFrom(dto.getEffectiveFrom())
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to persist retention policy {}: {}", policyId, ex.getMessage());
            }
        }

        return dto;
    }

    @Override
    @Transactional
    public SupportRetentionPolicyDto updateRetentionPolicy(String policyId, UpdateRetentionPolicyRequest request, String companyScope) {
        SupportRetentionPolicyDto policy = getRetentionPolicy(policyId, companyScope);

        if (request.getName() != null && !request.getName().isBlank()) {
            policy.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            policy.setDescription(request.getDescription());
        }
        if (request.getRetentionDays() != null) {
            if (request.getRetentionDays() < 1 || request.getRetentionDays() > 3650) {
                throw new BadRequestException("Retention duration must be between 1 and 3650 days");
            }
            policy.setRetentionDays(request.getRetentionDays());
        }
        if (request.getCalculationBasis() != null) {
            policy.setCalculationBasis(request.getCalculationBasis());
        }
        if (request.getExpiryAction() != null) {
            policy.setExpiryAction(request.getExpiryAction());
        }
        if (request.getAllowHoldOverride() != null) {
            policy.setAllowHoldOverride(request.getAllowHoldOverride());
        }
        if (request.getStatus() != null) {
            policy.setStatus(request.getStatus().trim().toUpperCase(Locale.ROOT));
        }

        policy.setVersion(policy.getVersion() + 1);
        policy.setUpdatedAt(Instant.now());

        if (policyRepository != null) {
            try {
                policyRepository.findByPolicyId(policyId).ifPresent(entity -> {
                    entity.setName(policy.getName());
                    entity.setDescription(policy.getDescription());
                    entity.setRetentionDays(policy.getRetentionDays());
                    entity.setCalculationBasis(policy.getCalculationBasis());
                    entity.setExpiryAction(policy.getExpiryAction());
                    entity.setAllowHoldOverride(policy.getAllowHoldOverride());
                    entity.setStatus(policy.getStatus());
                    entity.setVersion(policy.getVersion());
                    policyRepository.save(entity);
                });
            } catch (Exception ex) {
                log.warn("Database update failed for retention policy {}: {}", policyId, ex.getMessage());
            }
        }

        return policy;
    }

    @Override
    public SupportRetentionPolicyDto resolvePolicyForAttachment(SupportAttachmentDto attachment) {
        if (attachment == null) {
            return policiesById.get("POL-DEFAULT-GLOBAL");
        }

        String companyId = attachment.getCompanyId();
        String filename = attachment.getOriginalFilename() != null ? attachment.getOriginalFilename().toLowerCase(Locale.ROOT) : "";

        // Precedence Rule 1: Active Company-specific policy
        if (companyId != null && !companyId.isBlank() && !"GLOBAL".equalsIgnoreCase(companyId)) {
            for (SupportRetentionPolicyDto p : policiesById.values()) {
                if ("ACTIVE".equalsIgnoreCase(p.getStatus()) && "COMPANY".equalsIgnoreCase(p.getScope()) && companyId.equalsIgnoreCase(p.getCompanyId())) {
                    return p;
                }
            }
        }

        // Precedence Rule 2: Active Category-specific policy (LOGS or BILLING)
        for (SupportRetentionPolicyDto p : policiesById.values()) {
            if ("ACTIVE".equalsIgnoreCase(p.getStatus()) && "CATEGORY".equalsIgnoreCase(p.getScope())) {
                String cat = p.getCategory() != null ? p.getCategory().toUpperCase(Locale.ROOT) : "";
                if ("LOGS".equalsIgnoreCase(cat) && (filename.endsWith(".log") || filename.endsWith(".txt") || filename.contains("dump"))) {
                    return p;
                }
                if ("BILLING".equalsIgnoreCase(cat) && (filename.contains("invoice") || filename.contains("receipt") || filename.contains("bill"))) {
                    return p;
                }
            }
        }

        // Precedence Rule 3: Default Global
        SupportRetentionPolicyDto fallback = policiesById.get("POL-DEFAULT-GLOBAL");
        if (fallback != null) {
            return fallback;
        }

        // Safety fallback if no policies loaded
        return SupportRetentionPolicyDto.builder()
                .policyId("POL-DEFAULT-GLOBAL")
                .name("Standard 1-Year Global Retention Policy")
                .scope("GLOBAL")
                .companyId("GLOBAL")
                .retentionDays(365)
                .calculationBasis("CREATION_TIME")
                .expiryAction("SOFT_DELETE")
                .allowHoldOverride(true)
                .status("ACTIVE")
                .build();
    }

    // =========================================================================
    // 4. Retention Details & Hold Safeguards
    // =========================================================================

    @Override
    public AttachmentRetentionDetailsResponse getAttachmentRetentionDetails(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Access to retention details is restricted to authorized support personnel");
        }

        SupportAttachmentDto att = findAttachment(attachmentId);
        validateTicketAccess(att.getTicketReference(), callerUserId, callerEmail, isSupportStaff, companyScope);

        SupportRetentionPolicyDto policy = resolvePolicyForAttachment(att);

        Instant created = att.getCreatedAt() != null ? att.getCreatedAt() : Instant.now();
        Instant deadline = att.getRetentionDeadline();
        if (deadline == null) {
            deadline = created.plus(policy.getRetentionDays() != null ? policy.getRetentionDays() : 365, ChronoUnit.DAYS);
            att.setRetentionDeadline(deadline);
            att.setRetentionPolicyId(policy.getPolicyId());
            updateAttachmentState(att);
        }

        boolean expired = Instant.now().isAfter(deadline);
        boolean isHold = Boolean.TRUE.equals(att.getRetentionHold());
        boolean isQuarantined = "QUARANTINED".equalsIgnoreCase(att.getStatus()) || "INTEGRITY_FAILED".equalsIgnoreCase(att.getStatus());
        boolean eligibleForDeletion = expired && !isHold && !isQuarantined && "AVAILABLE".equalsIgnoreCase(att.getStatus());

        String preservationNote = null;
        if (isHold) {
            preservationNote = "Protected from deletion by active legal/compliance retention hold: " + att.getRetentionHoldReason();
        } else if (isQuarantined) {
            preservationNote = "Protected from automatic deletion: security quarantine/integrity investigation required.";
        }

        return AttachmentRetentionDetailsResponse.builder()
                .attachmentId(attachmentId)
                .ticketReference(att.getTicketReference())
                .policyId(policy.getPolicyId())
                .policyName(policy.getName())
                .policyScope(policy.getScope())
                .retentionDays(policy.getRetentionDays())
                .expiryAction(policy.getExpiryAction())
                .createdAt(created)
                .retentionDeadline(deadline)
                .expired(expired)
                .retentionHold(isHold)
                .retentionHoldReason(att.getRetentionHoldReason())
                .retentionHoldByUserId(att.getRetentionHoldByUserId())
                .retentionHoldAt(att.getRetentionHoldAt())
                .eligibleForDeletion(eligibleForDeletion)
                .preservationNote(preservationNote)
                .build();
    }

    @Override
    @Transactional
    public AttachmentRetentionDetailsResponse applyRetentionHold(
            String attachmentId,
            ApplyRetentionHoldRequest request,
            Long callerUserId,
            String callerEmail,
            String callerName,
            String callerRole,
            String companyScope) {

        if (callerRole == null || (!callerRole.contains("SUPERVISOR") && !callerRole.contains("ADMIN"))) {
            throw new AccessDeniedException("Retention holds require SUPPORT_SUPERVISOR or SUPPORT_ADMIN permissions");
        }

        if (request == null || request.getReason() == null || request.getReason().isBlank()) {
            throw new BadRequestException("Retention hold reason is required");
        }

        SupportAttachmentDto att = findAttachment(attachmentId);
        validateTicketAccess(att.getTicketReference(), callerUserId, callerEmail, true, companyScope);

        att.setRetentionHold(true);
        att.setRetentionHoldReason(request.getReason().trim());
        att.setRetentionHoldByUserId(callerUserId);
        att.setRetentionHoldAt(Instant.now());
        updateAttachmentState(att);

        recordEvidence(SupportAttachmentEvidenceDto.builder()
                .attachmentId(attachmentId)
                .ticketReference(att.getTicketReference())
                .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                .eventType("RETENTION_HOLD_APPLIED")
                .actorType("AGENT")
                .actorUserId(callerUserId)
                .actorEmail(callerEmail)
                .actorName(callerName)
                .actorRole(callerRole)
                .reasonCode(request.getReason())
                .retentionDeadline(att.getRetentionDeadline())
                .outcome("SUCCESS")
                .details("Legal/compliance retention hold applied: " + request.getReason())
                .build());

        return getAttachmentRetentionDetails(attachmentId, callerUserId, callerEmail, true, companyScope);
    }

    @Override
    @Transactional
    public AttachmentRetentionDetailsResponse removeRetentionHold(
            String attachmentId,
            String reason,
            Long callerUserId,
            String callerEmail,
            String callerName,
            String callerRole,
            String companyScope) {

        if (callerRole == null || (!callerRole.contains("SUPERVISOR") && !callerRole.contains("ADMIN"))) {
            throw new AccessDeniedException("Removing retention holds requires SUPPORT_SUPERVISOR or SUPPORT_ADMIN permissions");
        }

        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("Removal reason is required to release a retention hold");
        }

        SupportAttachmentDto att = findAttachment(attachmentId);
        validateTicketAccess(att.getTicketReference(), callerUserId, callerEmail, true, companyScope);

        String previousReason = att.getRetentionHoldReason();
        att.setRetentionHold(false);
        att.setRetentionHoldReason(null);
        att.setRetentionHoldByUserId(null);
        att.setRetentionHoldAt(null);
        updateAttachmentState(att);

        recordEvidence(SupportAttachmentEvidenceDto.builder()
                .attachmentId(attachmentId)
                .ticketReference(att.getTicketReference())
                .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                .eventType("RETENTION_HOLD_REMOVED")
                .actorType("AGENT")
                .actorUserId(callerUserId)
                .actorEmail(callerEmail)
                .actorName(callerName)
                .actorRole(callerRole)
                .reasonCode(reason)
                .retentionDeadline(att.getRetentionDeadline())
                .outcome("SUCCESS")
                .details(String.format("Retention hold released. Previous reason: %s. Release rationale: %s", previousReason, reason))
                .build());

        return getAttachmentRetentionDetails(attachmentId, callerUserId, callerEmail, true, companyScope);
    }

    // =========================================================================
    // 5. Expiry Evaluation & Controlled Deletion Processing
    // =========================================================================

    @Override
    @Transactional
    public RetentionEvaluationBatchResult evaluateAndProcessRetentionExpiry(int batchLimit, String companyScope) {
        int limit = batchLimit > 0 ? Math.min(batchLimit, 100) : 50;

        RetentionEvaluationBatchResult result = RetentionEvaluationBatchResult.builder()
                .evaluatedCount(0)
                .expiredCount(0)
                .holdProtectedCount(0)
                .quarantinedPreservedCount(0)
                .deletedCount(0)
                .failedCount(0)
                .build();

        Instant now = Instant.now();

        // Evaluate cached and persisted attachments
        List<SupportAttachmentDto> candidates = new ArrayList<>(attachmentCache.values());

        for (SupportAttachmentDto att : candidates) {
            if (result.getEvaluatedCount() >= limit) break;

            if (companyScope != null && !companyScope.isBlank() && !"GLOBAL".equalsIgnoreCase(companyScope)) {
                if (att.getCompanyId() != null && !companyScope.equalsIgnoreCase(att.getCompanyId())) {
                    continue;
                }
            }

            result.setEvaluatedCount(result.getEvaluatedCount() + 1);

            Instant deadline = att.getRetentionDeadline();
            if (deadline == null) {
                SupportRetentionPolicyDto pol = resolvePolicyForAttachment(att);
                Instant created = att.getCreatedAt() != null ? att.getCreatedAt() : now;
                deadline = created.plus(pol.getRetentionDays(), ChronoUnit.DAYS);
                att.setRetentionDeadline(deadline);
                att.setRetentionPolicyId(pol.getPolicyId());
            }

            // Check if deadline has passed
            if (!now.isAfter(deadline)) {
                continue; // Not yet expired
            }

            result.setExpiredCount(result.getExpiredCount() + 1);

            // Invariant: Active hold strictly protects content from deletion
            if (Boolean.TRUE.equals(att.getRetentionHold())) {
                result.setHoldProtectedCount(result.getHoldProtectedCount() + 1);
                result.getHeldAttachmentIds().add(att.getAttachmentId());
                recordEvidence(SupportAttachmentEvidenceDto.builder()
                        .attachmentId(att.getAttachmentId())
                        .ticketReference(att.getTicketReference())
                        .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                        .eventType("RETENTION_EVALUATED")
                        .actorType("SCHEDULER")
                        .retentionDeadline(deadline)
                        .outcome("BLOCKED")
                        .details("Retention deadline passed but deletion blocked by active retention hold: " + att.getRetentionHoldReason())
                        .build());
                continue;
            }

            // Invariant: Quarantined or integrity-failed content must NOT be silently destroyed
            if ("QUARANTINED".equalsIgnoreCase(att.getStatus()) || "INTEGRITY_FAILED".equalsIgnoreCase(att.getStatus())) {
                result.setQuarantinedPreservedCount(result.getQuarantinedPreservedCount() + 1);
                recordEvidence(SupportAttachmentEvidenceDto.builder()
                        .attachmentId(att.getAttachmentId())
                        .ticketReference(att.getTicketReference())
                        .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                        .eventType("RETENTION_EVALUATED")
                        .actorType("SCHEDULER")
                        .retentionDeadline(deadline)
                        .outcome("BLOCKED")
                        .details("Preserved for security compliance review (status: " + att.getStatus() + ")")
                        .build());
                continue;
            }

            // Only delete if in AVAILABLE status
            if (!"AVAILABLE".equalsIgnoreCase(att.getStatus())) {
                continue;
            }

            // Execute deletion workflow
            try {
                recordEvidence(SupportAttachmentEvidenceDto.builder()
                        .attachmentId(att.getAttachmentId())
                        .ticketReference(att.getTicketReference())
                        .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                        .eventType("DELETION_REQUESTED")
                        .actorType("SCHEDULER")
                        .retentionDeadline(deadline)
                        .outcome("SUCCESS")
                        .details("Retention expired; initiating physical deletion")
                        .build());

                SupportRetentionPolicyDto pol = resolvePolicyForAttachment(att);
                if ("PERMANENT_DELETE".equalsIgnoreCase(pol.getExpiryAction())) {
                    String storageKey = resolveStorageKey(att);
                    storageService.deleteAttachment(storageKey);
                }

                att.setStatus("DELETED");
                att.setCanDownload(false);
                updateAttachmentState(att);

                recordEvidence(SupportAttachmentEvidenceDto.builder()
                        .attachmentId(att.getAttachmentId())
                        .ticketReference(att.getTicketReference())
                        .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                        .eventType("DELETION_COMPLETED")
                        .actorType("SCHEDULER")
                        .retentionDeadline(deadline)
                        .outcome("SUCCESS")
                        .details("Retention expiry deletion completed successfully")
                        .build());

                result.setDeletedCount(result.getDeletedCount() + 1);
                result.getDeletedAttachmentIds().add(att.getAttachmentId());

            } catch (Exception ex) {
                result.setFailedCount(result.getFailedCount() + 1);
                result.getFailureMessages().add(att.getAttachmentId() + ": " + ex.getMessage());

                recordEvidence(SupportAttachmentEvidenceDto.builder()
                        .attachmentId(att.getAttachmentId())
                        .ticketReference(att.getTicketReference())
                        .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                        .eventType("DELETION_FAILED")
                        .actorType("SCHEDULER")
                        .retentionDeadline(deadline)
                        .outcome("FAILURE")
                        .details("Storage deletion error: " + ex.getMessage())
                        .build());
            }
        }

        return result;
    }

    // =========================================================================
    // Helper Methods & Entity Mappers
    // =========================================================================

    private SupportAttachmentDto findAttachment(String attachmentId) {
        SupportAttachmentDto dto = attachmentCache.get(attachmentId);
        if (dto == null && attachmentRepository != null) {
            dto = attachmentRepository.findByAttachmentId(attachmentId).map(this::toAttachmentDto).orElse(null);
            if (dto != null) {
                attachmentCache.put(attachmentId, dto);
            }
        }
        if (dto == null) {
            throw new ResourceNotFoundException("SupportAttachment", "id", attachmentId);
        }
        return dto;
    }

    private void updateAttachmentState(SupportAttachmentDto att) {
        attachmentCache.put(att.getAttachmentId(), att);
        if (attachmentRepository != null) {
            try {
                attachmentRepository.findByAttachmentId(att.getAttachmentId()).ifPresent(e -> {
                    e.setStatus(att.getStatus());
                    e.setIntegrityStatus(att.getIntegrityStatus());
                    e.setIntegrityVerifiedAt(att.getIntegrityVerifiedAt());
                    e.setObservedChecksum(att.getObservedChecksum());
                    e.setRetentionPolicyId(att.getRetentionPolicyId());
                    e.setRetentionDeadline(att.getRetentionDeadline());
                    e.setRetentionHold(att.getRetentionHold());
                    e.setRetentionHoldReason(att.getRetentionHoldReason());
                    e.setRetentionHoldByUserId(att.getRetentionHoldByUserId());
                    e.setRetentionHoldAt(att.getRetentionHoldAt());
                    attachmentRepository.save(e);
                });
            } catch (Exception ex) {
                log.warn("Failed to persist attachment state updates: {}", ex.getMessage());
            }
        }
    }

    private void validateTicketAccess(String ticketReference, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope) {
        if (ticketReference == null || ticketReference.isBlank()) return;

        try {
            Optional<TicketDto> ticketOpt = supportTicketService.findTicketByReference(ticketReference.trim().toUpperCase(Locale.ROOT));
            if (ticketOpt.isPresent()) {
                TicketDto ticket = ticketOpt.get();
                if (companyScope != null && !companyScope.isBlank() && !"GLOBAL".equalsIgnoreCase(companyScope)) {
                    if (ticket.getCompanyId() != null && !companyScope.equalsIgnoreCase(ticket.getCompanyId())) {
                        throw new ResourceNotFoundException("SupportTicket", "reference", ticketReference);
                    }
                }
            }
        } catch (ResourceNotFoundException e) {
            throw e;
        } catch (Exception ignored) {}
    }

    private String resolveStorageKey(SupportAttachmentDto att) {
        return "support-attachments/" + att.getTicketReference() + "/" + att.getAttachmentId() + "-" + att.getSanitizedFilename();
    }

    private SupportAttachmentDto toAttachmentDto(SupportAttachmentEntity e) {
        return SupportAttachmentDto.builder()
                .attachmentId(e.getAttachmentId())
                .ticketReference(e.getTicketReference())
                .conversationId(e.getConversationId())
                .messageId(e.getMessageId())
                .noteId(e.getNoteId())
                .uploaderUserId(e.getUploaderUserId())
                .uploaderEmail(e.getUploaderEmail())
                .uploaderName(e.getUploaderName())
                .uploaderRole(e.getUploaderRole())
                .uploaderType(e.getUploaderType())
                .companyId(e.getCompanyId())
                .originalFilename(e.getOriginalFilename())
                .sanitizedFilename(e.getSanitizedFilename())
                .mediaType(e.getMediaType())
                .fileSize(e.getFileSize())
                .visibility(e.getVisibility())
                .status(e.getStatus())
                .validationStatus(e.getValidationStatus())
                .scanStatus(e.getScanStatus())
                .scannedAt(e.getScannedAt())
                .scannerName(e.getScannerName())
                .scanDetails(e.getScanDetails())
                .quarantineReason(e.getQuarantineReason())
                .sensitiveDataDetected(e.getSensitiveDataDetected())
                .sensitiveDataCategory(e.getSensitiveDataCategory())
                .scanAttemptCount(e.getScanAttemptCount())
                .sha256Checksum(e.getSha256Checksum())
                .contentVersion(e.getContentVersion() != null ? e.getContentVersion() : 1)
                .integrityStatus(e.getIntegrityStatus() != null ? e.getIntegrityStatus() : "UNVERIFIED")
                .integrityVerifiedAt(e.getIntegrityVerifiedAt())
                .observedChecksum(e.getObservedChecksum())
                .retentionPolicyId(e.getRetentionPolicyId())
                .retentionDeadline(e.getRetentionDeadline())
                .retentionHold(Boolean.TRUE.equals(e.getRetentionHold()))
                .retentionHoldReason(e.getRetentionHoldReason())
                .retentionHoldByUserId(e.getRetentionHoldByUserId())
                .retentionHoldAt(e.getRetentionHoldAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .canDownload("AVAILABLE".equalsIgnoreCase(e.getStatus()) && "CLEAN".equalsIgnoreCase(e.getScanStatus()))
                .build();
    }

    private SupportAttachmentEvidenceDto toEvidenceDto(SupportAttachmentEvidenceEntity e) {
        return SupportAttachmentEvidenceDto.builder()
                .evidenceId(e.getEvidenceId())
                .attachmentId(e.getAttachmentId())
                .ticketReference(e.getTicketReference())
                .contentVersion(e.getContentVersion())
                .eventType(e.getEventType())
                .eventTimestamp(e.getEventTimestamp())
                .actorType(e.getActorType())
                .actorUserId(e.getActorUserId())
                .actorEmail(e.getActorEmail())
                .actorName(e.getActorName())
                .actorRole(e.getActorRole())
                .correlationId(e.getCorrelationId())
                .reasonCode(e.getReasonCode())
                .expectedChecksum(e.getExpectedChecksum())
                .observedChecksum(e.getObservedChecksum())
                .retentionPolicyId(e.getRetentionPolicyId())
                .retentionDeadline(e.getRetentionDeadline())
                .outcome(e.getOutcome())
                .details(e.getDetails())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private SupportRetentionPolicyDto toPolicyDto(SupportRetentionPolicyEntity e) {
        return SupportRetentionPolicyDto.builder()
                .policyId(e.getPolicyId())
                .name(e.getName())
                .description(e.getDescription())
                .scope(e.getScope())
                .companyId(e.getCompanyId())
                .category(e.getCategory())
                .retentionDays(e.getRetentionDays())
                .calculationBasis(e.getCalculationBasis())
                .expiryAction(e.getExpiryAction())
                .allowHoldOverride(e.getAllowHoldOverride())
                .status(e.getStatus())
                .version(e.getVersion())
                .effectiveFrom(e.getEffectiveFrom())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
