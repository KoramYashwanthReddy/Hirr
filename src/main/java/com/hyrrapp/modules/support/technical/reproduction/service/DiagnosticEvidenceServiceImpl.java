package com.hyrrapp.modules.support.technical.reproduction.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseActivityEntity;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticEvidenceEntity;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseActivityRepository;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticEvidenceRepository;
import com.hyrrapp.modules.support.technical.reproduction.dto.EvidenceDetailDto;
import com.hyrrapp.modules.support.technical.reproduction.dto.UpdateEvidenceMetadataRequest;
import com.hyrrapp.modules.support.technical.reproduction.dto.UploadEvidenceRequest;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DiagnosticEvidenceServiceImpl implements DiagnosticEvidenceService {

    private static final long MAX_FILE_SIZE_BYTES = 50 * 1024 * 1024; // 50MB
    private static final Set<String> DISALLOWED_EXTENSIONS = Set.of(
            ".exe", ".bat", ".cmd", ".sh", ".vbs", ".dll", ".scr", ".msi", ".ps1", ".jar"
    );

    private final SupportDiagnosticEvidenceRepository evidenceRepository;
    private final SupportDiagnosticCaseActivityRepository activityRepository;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public EvidenceDetailDto uploadEvidence(UploadEvidenceRequest request, UserPrincipal principal) {
        log.info("Uploading diagnostic evidence for case: {}, report: {}", request.getCaseId(), request.getReportId());

        validateFile(request.getFileName(), request.getFileSize());

        String sanitizedTitle = secretSanitizer.sanitize(request.getTitle());
        String sanitizedDesc = secretSanitizer.sanitize(request.getDescription());
        String sanitizedPayload = secretSanitizer.sanitize(request.getContentPayload());
        String sanitizedFileName = secretSanitizer.sanitize(request.getFileName());

        boolean wasSanitized = !Objects.equals(sanitizedTitle, request.getTitle()) ||
                !Objects.equals(sanitizedDesc, request.getDescription()) ||
                !Objects.equals(sanitizedPayload, request.getContentPayload()) ||
                !Objects.equals(sanitizedFileName, request.getFileName());

        String sanitizationStatus = wasSanitized ? "SANITIZED" : "CLEAN";

        String checksum = request.getChecksum();
        if ((checksum == null || checksum.isBlank()) && sanitizedPayload != null) {
            checksum = calculateSha256(sanitizedPayload);
        }

        String evidenceId = "EVID-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        String authorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "system";
        String authorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "System User";

        SupportDiagnosticEvidenceEntity entity = SupportDiagnosticEvidenceEntity.builder()
                .evidenceId(evidenceId)
                .caseId(request.getCaseId())
                .reportId(request.getReportId())
                .evidenceType(request.getEvidenceType())
                .title(sanitizedTitle)
                .description(sanitizedDesc)
                .contentPayload(sanitizedPayload)
                .attachmentId(request.getAttachmentId())
                .fileName(sanitizedFileName)
                .fileSize(request.getFileSize())
                .mediaType(request.getMediaType())
                .checksum(checksum)
                .storagePath(request.getStoragePath())
                .visibility(request.getVisibility() != null ? request.getVisibility() : "INTERNAL_ONLY")
                .isSensitive(Boolean.TRUE.equals(request.getIsSensitive()))
                .sanitizationStatus(sanitizationStatus)
                .verificationStatus("UNVERIFIED")
                .lifecycleStatus("VALIDATED")
                .authorId(authorId)
                .authorName(authorName)
                .build();

        SupportDiagnosticEvidenceEntity saved = evidenceRepository.save(entity);

        recordCaseActivity(request.getCaseId(), "EVIDENCE_ATTACHED", authorId, authorName,
                null, evidenceId, "Uploaded evidence: " + sanitizedTitle);

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EvidenceDetailDto getEvidenceById(String evidenceId) {
        SupportDiagnosticEvidenceEntity entity = evidenceRepository.findByEvidenceId(evidenceId)
                .orElseThrow(() -> new IllegalArgumentException("Evidence not found: " + evidenceId));
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceDetailDto> getEvidenceForCase(String caseId, UserPrincipal principal) {
        List<SupportDiagnosticEvidenceEntity> list = evidenceRepository.findByCaseIdOrderByCreatedAtDesc(caseId);
        return list.stream().map(this::mapToDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceDetailDto> getEvidenceForReport(String reportId, UserPrincipal principal) {
        List<SupportDiagnosticEvidenceEntity> list = evidenceRepository.findByReportIdOrderByCreatedAtDesc(reportId);
        return list.stream().map(this::mapToDto).toList();
    }

    @Override
    @Transactional
    public EvidenceDetailDto updateEvidenceMetadata(String evidenceId, UpdateEvidenceMetadataRequest request, UserPrincipal principal) {
        SupportDiagnosticEvidenceEntity entity = evidenceRepository.findByEvidenceId(evidenceId)
                .orElseThrow(() -> new IllegalArgumentException("Evidence not found: " + evidenceId));

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            entity.setTitle(secretSanitizer.sanitize(request.getTitle()));
        }
        if (request.getDescription() != null) {
            entity.setDescription(secretSanitizer.sanitize(request.getDescription()));
        }
        if (request.getVisibility() != null) {
            entity.setVisibility(request.getVisibility());
        }
        if (request.getIsSensitive() != null) {
            entity.setIsSensitive(request.getIsSensitive());
        }
        if (request.getLifecycleStatus() != null) {
            entity.setLifecycleStatus(request.getLifecycleStatus());
        }
        if (request.getVerificationStatus() != null) {
            entity.setVerificationStatus(request.getVerificationStatus());
        }

        SupportDiagnosticEvidenceEntity saved = evidenceRepository.save(entity);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public EvidenceDetailDto reviewEvidence(String evidenceId, String verificationStatus, UserPrincipal principal) {
        SupportDiagnosticEvidenceEntity entity = evidenceRepository.findByEvidenceId(evidenceId)
                .orElseThrow(() -> new IllegalArgumentException("Evidence not found: " + evidenceId));

        String reviewer = principal != null && principal.getUsername() != null ? principal.getUsername() : "reviewer";
        entity.setVerificationStatus(verificationStatus != null ? verificationStatus : "VERIFIED");
        entity.setReviewedBy(reviewer);
        entity.setReviewedAt(LocalDateTime.now());

        SupportDiagnosticEvidenceEntity saved = evidenceRepository.save(entity);

        recordCaseActivity(entity.getCaseId(), "EVIDENCE_REVIEWED", reviewer, reviewer,
                null, entity.getVerificationStatus(), "Reviewed evidence: " + evidenceId);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public EvidenceDetailDto restrictEvidence(String evidenceId, UserPrincipal principal) {
        SupportDiagnosticEvidenceEntity entity = evidenceRepository.findByEvidenceId(evidenceId)
                .orElseThrow(() -> new IllegalArgumentException("Evidence not found: " + evidenceId));

        String actor = principal != null && principal.getUsername() != null ? principal.getUsername() : "system";
        entity.setVisibility("RESTRICTED");
        entity.setLifecycleStatus("RESTRICTED");
        entity.setIsSensitive(true);

        SupportDiagnosticEvidenceEntity saved = evidenceRepository.save(entity);

        recordCaseActivity(entity.getCaseId(), "EVIDENCE_RESTRICTED", actor, actor,
                "INTERNAL_ONLY", "RESTRICTED", "Restricted access to evidence: " + evidenceId);

        return mapToDto(saved);
    }

    private void validateFile(String fileName, Long fileSize) {
        if (fileSize != null && fileSize > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("File size (" + fileSize + " bytes) exceeds maximum limit of 50MB");
        }
        if (fileName != null) {
            String lower = fileName.toLowerCase();
            for (String ext : DISALLOWED_EXTENSIONS) {
                if (lower.endsWith(ext)) {
                    throw new IllegalArgumentException("Disallowed executable or script file extension: " + ext);
                }
            }
        }
    }

    private String calculateSha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return "sha256-error";
        }
    }

    private void recordCaseActivity(String caseId, String type, String actorId, String actorName,
                                    String prevVal, String newVal, String details) {
        if (caseId == null || caseId.isBlank()) return;
        try {
            SupportDiagnosticCaseActivityEntity activity = SupportDiagnosticCaseActivityEntity.builder()
                    .activityId("ACT-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                    .caseId(caseId)
                    .activityType(type)
                    .actorId(actorId)
                    .actorName(actorName)
                    .previousValue(prevVal)
                    .newValue(newVal)
                    .details(details)
                    .build();
            activityRepository.save(activity);
        } catch (Exception e) {
            log.warn("Failed to record case activity for case {}: {}", caseId, e.getMessage());
        }
    }

    private EvidenceDetailDto mapToDto(SupportDiagnosticEvidenceEntity entity) {
        return EvidenceDetailDto.builder()
                .evidenceId(entity.getEvidenceId())
                .caseId(entity.getCaseId())
                .reportId(entity.getReportId())
                .evidenceType(entity.getEvidenceType())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .contentPayload(entity.getContentPayload())
                .attachmentId(entity.getAttachmentId())
                .fileName(entity.getFileName())
                .fileSize(entity.getFileSize())
                .mediaType(entity.getMediaType())
                .checksum(entity.getChecksum())
                .storagePath(entity.getStoragePath())
                .visibility(entity.getVisibility())
                .isSensitive(entity.getIsSensitive())
                .sanitizationStatus(entity.getSanitizationStatus())
                .verificationStatus(entity.getVerificationStatus())
                .lifecycleStatus(entity.getLifecycleStatus())
                .reviewedBy(entity.getReviewedBy())
                .reviewedAt(entity.getReviewedAt())
                .authorId(entity.getAuthorId())
                .authorName(entity.getAuthorName())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }
}
