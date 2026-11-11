package com.hyrrapp.modules.referral.consent.dto;

import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateConsentEntity;
import com.hyrrapp.modules.referral.consent.model.CaptureMethod;
import com.hyrrapp.modules.referral.consent.model.ConsentPurpose;
import com.hyrrapp.modules.referral.consent.model.ConsentStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateConsentDto {

    private Long id;
    private Long candidateUserId;
    private Long companyId;
    private Long jobApplicationId;
    private Long referralSubmissionId;
    private ConsentPurpose consentPurpose;
    private ConsentStatus consentStatus;
    private String policyVersion;
    private String noticeVersion;
    private String presentedTextSnapshot;
    private String presentedTextHash;
    private CaptureMethod captureMethod;
    private LocalDateTime capturedAt;
    private LocalDateTime withdrawnAt;
    private String withdrawalReason;
    private Long supersededById;
    private String idempotencyKey;
    private String correlationId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static CandidateConsentDto fromEntity(ReferralCandidateConsentEntity entity) {
        if (entity == null) return null;
        return CandidateConsentDto.builder()
                .id(entity.getId())
                .candidateUserId(entity.getCandidateUserId())
                .companyId(entity.getCompanyId())
                .jobApplicationId(entity.getJobApplicationId())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .consentPurpose(entity.getConsentPurpose())
                .consentStatus(entity.getConsentStatus())
                .policyVersion(entity.getPolicyVersion())
                .noticeVersion(entity.getNoticeVersion())
                .presentedTextSnapshot(entity.getPresentedTextSnapshot())
                .presentedTextHash(entity.getPresentedTextHash())
                .captureMethod(entity.getCaptureMethod())
                .capturedAt(entity.getCapturedAt())
                .withdrawnAt(entity.getWithdrawnAt())
                .withdrawalReason(entity.getWithdrawalReason())
                .supersededById(entity.getSupersededById())
                .idempotencyKey(entity.getIdempotencyKey())
                .correlationId(entity.getCorrelationId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
