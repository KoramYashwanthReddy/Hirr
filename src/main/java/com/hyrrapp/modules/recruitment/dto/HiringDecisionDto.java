package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HiringDecisionDto {

    private Long id;
    private Long applicationId;
    private Long jobId;
    private Long companyId;
    private Long decisionMakerId;
    private String decisionMakerName;
    private HiringDecisionStatus decision;
    private String recommendation;
    private String rationale;
    private String notes;
    private Boolean requiresApproval;
    private ApprovalStatus approvalStatus;
    private Long approverId;
    private String approverName;
    private String approvalNotes;
    private LocalDateTime approvedAt;
    private Boolean isOverride;
    private Boolean isOverridden;
    private String overrideReason;
    private String originalDecision;
    private Long overrideActorId;
    private LocalDateTime decidedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Boolean getIsOverridden() {
        return isOverridden != null ? isOverridden : isOverride;
    }
}
