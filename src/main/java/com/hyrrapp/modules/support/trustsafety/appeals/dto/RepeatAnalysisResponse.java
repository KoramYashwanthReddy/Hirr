package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RepeatAnalysisResponse {

    private Long id;
    private String targetType;
    private Long targetId;
    private String targetName;
    private Integer qualifyingCaseCount;
    private Integer substantiatedFindingCount;
    private Integer executedEnforcementCount;
    private Integer overturnedAppealsExcluded;
    private Integer pendingAppealsCount;
    private List<String> relatedInvestigationReferences;
    private String matchingCriteriaSummary;
    private String patternFlagReason;
    private String confidenceAssessment;
    private Boolean humanReviewed;
    private String humanReviewerId;
    private String humanReviewNotes;
    private LocalDateTime humanReviewedAt;
    private LocalDateTime analyzedAt;
    private String humanReviewNotice;
}

