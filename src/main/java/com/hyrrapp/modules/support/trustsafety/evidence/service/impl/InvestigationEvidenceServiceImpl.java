package com.hyrrapp.modules.support.trustsafety.evidence.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.attachment.storage.SupportAttachmentStorageService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.*;
import com.hyrrapp.modules.support.trustsafety.evidence.entity.*;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.*;
import com.hyrrapp.modules.support.trustsafety.evidence.service.ConfidentialityAccessService;
import com.hyrrapp.modules.support.trustsafety.evidence.service.InvestigationEvidenceService;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvestigationEvidenceServiceImpl implements InvestigationEvidenceService {

    private final TrustSafetyEvidenceItemRepository evidenceItemRepository;
    private final TrustSafetyEvidenceHandlingHistoryRepository historyRepository;
    private final TrustSafetyEvidenceIntegrityLogRepository integrityLogRepository;
    private final TrustSafetyAccessGrantRepository accessGrantRepository;
    private final TrustSafetyEnforcementActionRepository enforcementActionRepository;
    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;
    private final ObjectProvider<SupportAttachmentStorageService> storageServiceProvider;
    private final ConfidentialityAccessService accessService;

    private static final AtomicLong REFERENCE_COUNTER = new AtomicLong(100);

    @Override
    @Transactional
    public EvidenceItemResponse registerEvidence(Long investigationId, RegisterEvidenceRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canRegisterEvidence()) {
            throw new AccessDeniedException("Access denied: cannot register investigation evidence");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Investigator";

        String reference = generateEvidenceReference();

        // 1. Process byte content and compute SHA-256 cryptographic digest
        byte[] contentBytes = null;
        if (request.getContentBase64() != null && !request.getContentBase64().isBlank()) {
            try {
                contentBytes = Base64.getDecoder().decode(request.getContentBase64());
            } catch (IllegalArgumentException e) {
                contentBytes = request.getContentBase64().getBytes(StandardCharsets.UTF_8);
            }
        }

        String calculatedDigest = null;
        if (contentBytes != null && contentBytes.length > 0) {
            calculatedDigest = calculateSha256(contentBytes);
        } else if (request.getPrecomputedDigest() != null && !request.getPrecomputedDigest().isBlank()) {
            calculatedDigest = request.getPrecomputedDigest();
        } else {
            // Default digest based on title and metadata to preserve content consistency
            calculatedDigest = calculateSha256((request.getTitle() + ":" + request.getEvidenceType() + ":" + reference).getBytes(StandardCharsets.UTF_8));
        }

        // 2. Storage integration
        String storageKey = null;
        long fileSizeBytes = contentBytes != null ? contentBytes.length : 0L;
        SupportAttachmentStorageService storageService = storageServiceProvider.getIfAvailable();
        if (storageService != null && contentBytes != null && contentBytes.length > 0) {
            try {
                String safeName = request.getOriginalFilename() != null ? request.getOriginalFilename() : "evidence.bin";
                storageKey = storageService.storeAttachment(
                        investigation.getInvestigationReference(),
                        reference,
                        safeName,
                        contentBytes,
                        request.getMediaType() != null ? request.getMediaType() : "application/octet-stream"
                );
            } catch (Exception ex) {
                log.warn("Storage service store failed, falling back to logical key: {}", ex.getMessage());
                storageKey = "evidence/" + investigation.getInvestigationReference() + "/" + reference;
            }
        } else {
            storageKey = "evidence/" + investigation.getInvestigationReference() + "/" + reference;
        }

        TrustSafetyEvidenceItemEntity entity = TrustSafetyEvidenceItemEntity.builder()
                .evidenceReference(reference)
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .evidenceType(request.getEvidenceType())
                .title(request.getTitle())
                .description(request.getDescription())
                .sourceType(request.getSourceType())
                .sourceReference(request.getSourceReference())
                .sourceRecordId(request.getSourceRecordId())
                .sensitivityLevel(request.getSensitivityLevel() != null ? request.getSensitivityLevel() : "STANDARD_INTERNAL")
                .status("REGISTERED")
                .storageKey(storageKey)
                .originalFilename(request.getOriginalFilename())
                .mediaType(request.getMediaType())
                .fileSizeBytes(fileSizeBytes)
                .sha256Digest(calculatedDigest)
                .isVerified(false)
                .registeredById(actorId)
                .registeredByName(actorName)
                .registeredAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        TrustSafetyEvidenceItemEntity saved = evidenceItemRepository.save(entity);

        // 3. Chain of Custody / Handling History
        TrustSafetyEvidenceHandlingHistoryEntity history = TrustSafetyEvidenceHandlingHistoryEntity.builder()
                .evidenceId(saved.getId())
                .evidenceReference(saved.getEvidenceReference())
                .actionType("REGISTERED")
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(resolveActorRole(principal))
                .reason("Initial evidence artifact registration into investigation record.")
                .previousValue(null)
                .newValue("REGISTERED")
                .createdAt(LocalDateTime.now())
                .build();
        historyRepository.save(history);

        // 4. Audit Log
        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "EVIDENCE_REGISTERED",
                null,
                "REGISTERED",
                actorId,
                actorName,
                "Registered evidence item " + saved.getEvidenceReference() + " (" + saved.getTitle() + ")",
                String.format("{\"evidenceId\":%d,\"digest\":\"%s\",\"type\":\"%s\"}", saved.getId(), saved.getSha256Digest(), saved.getEvidenceType())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceItemResponse> getEvidenceByInvestigationId(Long investigationId, UserPrincipal principal) {
        if (!securityEvaluator.canViewEvidence(investigationId, "STANDARD_INTERNAL")) {
            throw new AccessDeniedException("Access denied: cannot view evidence for investigation");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        List<TrustSafetyEvidenceItemEntity> items = evidenceItemRepository.findByInvestigationId(investigationId);
        Long userId = principal != null ? principal.getId() : null;

        return items.stream()
                .filter(item -> {
                    // Check sensitivity permission
                    if ("HIGHLY_RESTRICTED".equalsIgnoreCase(item.getSensitivityLevel())) {
                        boolean hasGeneralAccess = securityEvaluator.canViewEvidence(investigationId, "HIGHLY_RESTRICTED");
                        boolean hasGrant = userId != null && accessService.hasActiveGrant(investigationId, item.getId(), userId, "VIEW_METADATA");
                        return hasGeneralAccess || hasGrant;
                    }
                    return true;
                })
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public EvidenceItemResponse getEvidenceById(Long evidenceId, UserPrincipal principal) {
        TrustSafetyEvidenceItemEntity item = evidenceItemRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found with id: " + evidenceId));

        Long userId = principal != null ? principal.getId() : null;
        if (!securityEvaluator.canViewEvidence(item.getInvestigationId(), item.getSensitivityLevel())) {
            boolean hasGrant = userId != null && accessService.hasActiveGrant(item.getInvestigationId(), item.getId(), userId, "VIEW_METADATA");
            if (!hasGrant) {
                throw new AccessDeniedException("Access denied to view evidence " + item.getEvidenceReference());
            }
        }

        return mapToResponse(item);
    }

    @Override
    @Transactional
    public EvidenceItemResponse updateEvidenceMetadata(Long evidenceId, UpdateEvidenceMetadataRequest request, UserPrincipal principal) {
        TrustSafetyEvidenceItemEntity item = evidenceItemRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found with id: " + evidenceId));

        if (!securityEvaluator.canUpdateEvidence(item.getInvestigationId())) {
            throw new AccessDeniedException("Access denied: cannot update evidence metadata");
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Investigator";

        String prevDetails = "Title: " + item.getTitle() + ", Status: " + item.getStatus();

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            item.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            item.setDescription(request.getDescription());
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            item.setStatus(request.getStatus());
        }
        item.setUpdatedAt(LocalDateTime.now());

        TrustSafetyEvidenceItemEntity saved = evidenceItemRepository.save(item);

        TrustSafetyEvidenceHandlingHistoryEntity history = TrustSafetyEvidenceHandlingHistoryEntity.builder()
                .evidenceId(saved.getId())
                .evidenceReference(saved.getEvidenceReference())
                .actionType("METADATA_UPDATED")
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(resolveActorRole(principal))
                .reason(request.getReason())
                .previousValue(prevDetails)
                .newValue("Title: " + saved.getTitle() + ", Status: " + saved.getStatus())
                .createdAt(LocalDateTime.now())
                .build();
        historyRepository.save(history);

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                "EVIDENCE_METADATA_UPDATED",
                null,
                saved.getStatus(),
                actorId,
                actorName,
                "Updated metadata for evidence " + saved.getEvidenceReference() + ": " + request.getReason(),
                String.format("{\"evidenceId\":%d,\"newStatus\":\"%s\"}", saved.getId(), saved.getStatus())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public EvidenceItemResponse changeSensitivity(Long evidenceId, ChangeSensitivityRequest request, UserPrincipal principal) {
        TrustSafetyEvidenceItemEntity item = evidenceItemRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found with id: " + evidenceId));

        if (!securityEvaluator.canChangeEvidenceSensitivity()) {
            throw new AccessDeniedException("Access denied: cannot modify evidence sensitivity classification");
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Investigator";

        String prevLevel = item.getSensitivityLevel();
        item.setSensitivityLevel(request.getNewSensitivityLevel());
        item.setUpdatedAt(LocalDateTime.now());

        TrustSafetyEvidenceItemEntity saved = evidenceItemRepository.save(item);

        TrustSafetyEvidenceHandlingHistoryEntity history = TrustSafetyEvidenceHandlingHistoryEntity.builder()
                .evidenceId(saved.getId())
                .evidenceReference(saved.getEvidenceReference())
                .actionType("SENSITIVITY_CHANGED")
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(resolveActorRole(principal))
                .reason(request.getReason())
                .previousValue(prevLevel)
                .newValue(saved.getSensitivityLevel())
                .createdAt(LocalDateTime.now())
                .build();
        historyRepository.save(history);

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                "EVIDENCE_SENSITIVITY_CHANGED",
                prevLevel,
                saved.getSensitivityLevel(),
                actorId,
                actorName,
                "Changed sensitivity level for evidence " + saved.getEvidenceReference() + " to " + saved.getSensitivityLevel(),
                String.format("{\"evidenceId\":%d,\"reason\":\"%s\"}", saved.getId(), request.getReason())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceHandlingHistoryResponse> getEvidenceHistory(Long evidenceId, UserPrincipal principal) {
        TrustSafetyEvidenceItemEntity item = evidenceItemRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found with id: " + evidenceId));

        if (!securityEvaluator.canViewEvidence(item.getInvestigationId(), item.getSensitivityLevel())) {
            throw new AccessDeniedException("Access denied to view evidence history");
        }

        return historyRepository.findByEvidenceIdOrderByCreatedAtDesc(evidenceId).stream()
                .map(this::mapToHistoryResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public byte[] retrieveEvidenceContent(Long evidenceId, UserPrincipal principal) {
        TrustSafetyEvidenceItemEntity item = evidenceItemRepository.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found with id: " + evidenceId));

        Long userId = principal != null ? principal.getId() : null;
        if (!securityEvaluator.canViewEvidence(item.getInvestigationId(), item.getSensitivityLevel())) {
            boolean hasGrant = userId != null && accessService.hasActiveGrant(item.getInvestigationId(), item.getId(), userId, "RETRIEVE_CONTENT");
            if (!hasGrant) {
                throw new AccessDeniedException("Access denied to retrieve content for evidence " + item.getEvidenceReference());
            }
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Investigator";

        // Record content access event in handling history
        TrustSafetyEvidenceHandlingHistoryEntity history = TrustSafetyEvidenceHandlingHistoryEntity.builder()
                .evidenceId(item.getId())
                .evidenceReference(item.getEvidenceReference())
                .actionType("ACCESS_RETRIEVED")
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(resolveActorRole(principal))
                .reason("Authorized content retrieval executed.")
                .previousValue(null)
                .newValue("DOWNLOADED")
                .createdAt(LocalDateTime.now())
                .build();
        historyRepository.save(history);

        SupportAttachmentStorageService storageService = storageServiceProvider.getIfAvailable();
        if (storageService != null && item.getStorageKey() != null) {
            try {
                if (storageService.exists(item.getStorageKey())) {
                    return storageService.retrieveAttachment(item.getStorageKey());
                }
            } catch (Exception ex) {
                log.warn("Storage retrieval failed for key {}: {}", item.getStorageKey(), ex.getMessage());
            }
        }

        // Fallback to placeholder/metadata representation if file absent on physical drive
        return ("Evidence Reference: " + item.getEvidenceReference() + "\nTitle: " + item.getTitle() +
                "\nDigest: " + item.getSha256Digest() + "\nDescription: " + item.getDescription()).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    @Transactional(readOnly = true)
    public EvidenceDashboardStatsDto getDashboardStats(UserPrincipal principal) {
        return EvidenceDashboardStatsDto.builder()
                .totalEvidenceItems(evidenceItemRepository.count())
                .verifiedIntegrityItems(evidenceItemRepository.countByIsVerifiedTrue())
                .integrityMismatchCount(integrityLogRepository.countByVerificationStatus("INTEGRITY_MISMATCH"))
                .activeAccessGrants(accessGrantRepository.countByIsRevokedFalseAndExpiresAtAfter(LocalDateTime.now()))
                .pendingEnforcementRecommendations(enforcementActionRepository.countByStatus("PENDING_APPROVAL"))
                .executedEnforcementActions(enforcementActionRepository.countByStatus("EXECUTED"))
                .build();
    }

    private String calculateSha256(byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content);
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    private String generateEvidenceReference() {
        int year = LocalDateTime.now().getYear();
        return String.format("EVD-%d-%04d", year, REFERENCE_COUNTER.incrementAndGet());
    }

    private String resolveActorRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return "ROLE_USER";
        return principal.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .findFirst()
                .orElse("ROLE_USER");
    }

    private EvidenceItemResponse mapToResponse(TrustSafetyEvidenceItemEntity e) {
        return EvidenceItemResponse.builder()
                .id(e.getId())
                .evidenceReference(e.getEvidenceReference())
                .investigationId(e.getInvestigationId())
                .investigationReference(e.getInvestigationReference())
                .evidenceType(e.getEvidenceType())
                .title(e.getTitle())
                .description(e.getDescription())
                .sourceType(e.getSourceType())
                .sourceReference(e.getSourceReference())
                .sourceRecordId(e.getSourceRecordId())
                .sensitivityLevel(e.getSensitivityLevel())
                .status(e.getStatus())
                .storageKey(e.getStorageKey())
                .originalFilename(e.getOriginalFilename())
                .mediaType(e.getMediaType())
                .fileSizeBytes(e.getFileSizeBytes())
                .sha256Digest(e.getSha256Digest())
                .isVerified(e.getIsVerified())
                .lastVerifiedAt(e.getLastVerifiedAt())
                .registeredById(e.getRegisteredById())
                .registeredByName(e.getRegisteredByName())
                .registeredAt(e.getRegisteredAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private EvidenceHandlingHistoryResponse mapToHistoryResponse(TrustSafetyEvidenceHandlingHistoryEntity h) {
        return EvidenceHandlingHistoryResponse.builder()
                .id(h.getId())
                .evidenceId(h.getEvidenceId())
                .evidenceReference(h.getEvidenceReference())
                .actionType(h.getActionType())
                .actorId(h.getActorId())
                .actorName(h.getActorName())
                .actorRole(h.getActorRole())
                .reason(h.getReason())
                .previousValue(h.getPreviousValue())
                .newValue(h.getNewValue())
                .createdAt(h.getCreatedAt())
                .build();
    }
}

