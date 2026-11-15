package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TechnicalResolutionResponse {

    private Long id;
    private String resolutionReference;
    private String caseId;
    private Long problemId;
    private String handoffId;
    private Long correctiveActionId;
    private String companyId;
    private String title;
    private String technicalSummary;
    private String proposedFixDescription;
    private String rootCauseReference;
    private String affectedComponent;
    private String affectedEnvironment;
    private String affectedVersion;
    private String fixVersion;
    private String implementationReference;
    private String authorId;
    private String authorName;
    private String responsibleTeam;
    private String status;
    private String verificationOutcome;
    private Integer mandatoryCriteriaCount;
    private Integer passedCriteriaCount;
    private Integer failedCriteriaCount;
    private Integer blockedCriteriaCount;
    private Integer reopenCount;
    private String rejectionReason;
    private String reopenReason;
    private LocalDateTime submittedAt;
    private LocalDateTime verifiedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime rejectedAt;
    private LocalDateTime reopenedAt;
    private String approvedById;
    private String approvedByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Optional embedded details for deep-dive inspection
    private VerificationPlanResponse activePlan;
    private List<VerificationCriterionResponse> criteria;
    private List<RegressionEvidenceResponse> evidence;
    private List<ResolutionReviewResponse> reviews;
    private List<ResolutionReopenResponse> reopens;
    private List<ResolutionEventResponse> events;
}

