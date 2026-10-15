package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ActiveWorkflowCaseDto {
    private Long caseId;
    private String caseNumber;
    private Long companyId;
    private String companyName;
    private String status; // DRAFT, SUBMITTED, UNDER_REVIEW, ACTION_REQUIRED, APPROVED, REJECTED, SUSPENDED
    private String currentStageKey;
    private String currentStageName;
    private int completionPercentage;
    private Long workflowVersionId;
    private Integer workflowVersionNumber;
    private String workflowName;
    private LocalDateTime submittedAt;
    private LocalDateTime completedAt;
    private String priority;
    private String notes;
    private String rejectionReason;
    private String decisionReason;
    private LocalDateTime finalDecisionAt;
    private LocalDateTime reopenedAt;
    private String reopenedBy;
    private String reopenedReason;
    private boolean isFullyApproved;
    private boolean canSubmitFinalReview;
    private String nextActionableStageKey;
    private String nextActionableStageName;
    private String lastSavedStageKey;
    private LocalDateTime lastSavedAt;
    private int actionableStageCount;
    private int completedStageCount;
    private int totalApplicableStages;
    private boolean requiresAction;
    private int inReviewStageCount;

    public boolean getRequiresAction() {
        return requiresAction;
    }
    @Builder.Default
    private List<StageExecutionDto> stages = new ArrayList<>();
    @Builder.Default
    private List<String> outstandingRequirements = new ArrayList<>();
}
