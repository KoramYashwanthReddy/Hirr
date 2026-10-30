package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalibrationWorkspaceDto {

    private Long id;
    private Long companyId;
    private Long applicationId;
    private Long jobId;
    private String jobTitle;
    private Long candidateId;
    private String candidateName;
    private boolean candidateAnonymized;
    private String consensusStatus;
    private String consensusOutcome;
    private String consensusRationale;
    private Long consensusRecordedByUserId;
    private String consensusRecordedByName;
    private LocalDateTime consensusRecordedAt;
    private String decisionReadinessStatus;
    private List<String> decisionBlockers;
    private Long hiringDecisionId;
    private String officialDecision;
    private String officialApprovalStatus;
    private int roundsCount;
    private int reviewersCount;
    private int completedReviewersCount;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
