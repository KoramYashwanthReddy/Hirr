package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DecisionReadinessDto {

    private Long workspaceId;
    private Long applicationId;
    private boolean isReadyForDecision;
    private String status;
    private List<String> blockers;
    private int totalAssignedReviewers;
    private int completedReviewers;
    private String completedReviewsRatio;
    private int unresolvedActionItemsCount;
    private int openDiscussionTopicsCount;
    private boolean consensusRecorded;
    private String consensusOutcome;
    private boolean officialDecisionExists;
    private String officialDecisionStatus;
}
