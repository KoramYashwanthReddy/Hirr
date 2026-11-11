package com.hyrrapp.modules.referral.linking.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.referral.linking.model.LinkageConflictStatus;
import com.hyrrapp.modules.referral.linking.model.LinkageConflictType;
import com.hyrrapp.modules.referral.linking.model.LinkageResolutionDecision;
import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LinkageConflictDto {
    private Long id;
    private String conflictReference;
    private Long jobApplicationId;
    private Long existingLinkageId;
    private Long competingReferralSubmissionId;
    private Long companyId;
    private LinkageConflictType conflictType;
    private LinkageConflictStatus conflictStatus;
    private String conflictDetails;
    private LinkageResolutionDecision resolutionDecision;
    private String resolutionReason;
    private Long resolvedByUserId;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

