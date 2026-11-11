package com.hyrrapp.modules.referral.consent.dto;

import com.hyrrapp.modules.referral.consent.entity.ReferralVerificationEvidenceEntity;
import com.hyrrapp.modules.referral.consent.model.EvidenceCategory;
import com.hyrrapp.modules.referral.consent.model.EvidenceSource;
import com.hyrrapp.modules.referral.consent.model.EvidenceVerificationStatus;
import com.hyrrapp.modules.referral.consent.model.RetentionClassification;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationEvidenceDto {

    private Long id;
    private Long jobApplicationId;
    private Long referralSubmissionId;
    private Long companyId;
    private Long candidateUserId;
    private Long verificationRecordId;
    private String verificationRecordType;
    private EvidenceCategory evidenceCategory;
    private String documentReference;
    private String fileName;
    private String contentType;
    private Long fileSizeBytes;
    private String fileChecksumSha256;
    private EvidenceSource evidenceSource;
    private Long submittedByUserId;
    private LocalDateTime submittedAt;
    private EvidenceVerificationStatus verificationStatus;
    private String reviewDecisionNotes;
    private Long reviewedByUserId;
    private LocalDateTime reviewedAt;
    private RetentionClassification retentionClassification;
    private LocalDateTime retentionExpiresAt;
    private Boolean isArchived;
    private String idempotencyKey;
    private String correlationId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static VerificationEvidenceDto fromEntity(ReferralVerificationEvidenceEntity entity) {
        if (entity == null) return null;
        return VerificationEvidenceDto.builder()
                .id(entity.getId())
                .jobApplicationId(entity.getJobApplicationId())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .companyId(entity.getCompanyId())
                .candidateUserId(entity.getCandidateUserId())
                .verificationRecordId(entity.getVerificationRecordId())
                .verificationRecordType(entity.getVerificationRecordType())
                .evidenceCategory(entity.getEvidenceCategory())
                .documentReference(entity.getDocumentReference())
                .fileName(entity.getFileName())
                .contentType(entity.getContentType())
                .fileSizeBytes(entity.getFileSizeBytes())
                .fileChecksumSha256(entity.getFileChecksumSha256())
                .evidenceSource(entity.getEvidenceSource())
                .submittedByUserId(entity.getSubmittedByUserId())
                .submittedAt(entity.getSubmittedAt())
                .verificationStatus(entity.getVerificationStatus())
                .reviewDecisionNotes(entity.getReviewDecisionNotes())
                .reviewedByUserId(entity.getReviewedByUserId())
                .reviewedAt(entity.getReviewedAt())
                .retentionClassification(entity.getRetentionClassification())
                .retentionExpiresAt(entity.getRetentionExpiresAt())
                .isArchived(entity.getIsArchived())
                .idempotencyKey(entity.getIdempotencyKey())
                .correlationId(entity.getCorrelationId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
