package com.hyrrapp.modules.referral.hiring.dto;

import com.hyrrapp.modules.referral.hiring.model.HiringVerificationStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HiringVerificationDto {
    private Long id;
    private Long referralSubmissionId;
    private Long jobApplicationId;
    private Long candidateUserId;
    private Long companyId;
    private Long jobId;
    private Long offerId;
    private Integer offerVersion;
    private HiringVerificationStatus status;
    private LocalDateTime verifiedAt;
    private Long verifiedByUserId;
    private String decisionReason;
    private String verificationNotes;
    private String evidenceReference;
    private String evidenceType;
    private String idempotencyKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

