package com.hyrrapp.modules.referral.consent.dto;

import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateDisclosureEntity;
import com.hyrrapp.modules.referral.consent.model.DisclosureStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralDisclosureDto {

    private Long id;
    private Long candidateUserId;
    private Long referralSubmissionId;
    private Long jobApplicationId;
    private Long companyId;
    private Long jobId;
    private String referrerDisplayName;
    private String campaignCode;
    private DisclosureStatus disclosureStatus;
    private String disclosureNoticeVersion;
    private LocalDateTime presentedAt;
    private LocalDateTime acknowledgedAt;
    private String idempotencyKey;
    private String correlationId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ReferralDisclosureDto fromEntity(ReferralCandidateDisclosureEntity entity) {
        if (entity == null) return null;
        return ReferralDisclosureDto.builder()
                .id(entity.getId())
                .candidateUserId(entity.getCandidateUserId())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .jobApplicationId(entity.getJobApplicationId())
                .companyId(entity.getCompanyId())
                .jobId(entity.getJobId())
                .referrerDisplayName(entity.getReferrerDisplayName())
                .campaignCode(entity.getCampaignCode())
                .disclosureStatus(entity.getDisclosureStatus())
                .disclosureNoticeVersion(entity.getDisclosureNoticeVersion())
                .presentedAt(entity.getPresentedAt())
                .acknowledgedAt(entity.getAcknowledgedAt())
                .idempotencyKey(entity.getIdempotencyKey())
                .correlationId(entity.getCorrelationId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
