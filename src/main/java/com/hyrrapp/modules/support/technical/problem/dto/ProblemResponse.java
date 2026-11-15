package com.hyrrapp.modules.support.technical.problem.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProblemResponse {

    private Long problemId;
    private String problemReference;
    private String title;
    private String summary;
    private String description;
    private String category;
    private String classification;
    private String severity;
    private String priority;
    private String status;
    private String detectionSource;

    private String affectedComponent;
    private String affectedService;
    private String affectedEnvironment;
    private String affectedVersion;

    private String assignedInvestigatorId;
    private String assignedInvestigatorName;
    private String owningTeamId;
    private String owningTeamName;

    private String suspectedRootCause;
    private String confirmedRootCause;
    private LocalDateTime confirmedAt;
    private String confirmedBy;
    private String resolutionSummary;

    private Integer linkedCaseCount;
    private Integer observedFailureCount;
    private Long hypothesisCount;
    private Long workaroundCount;
    private Long correctiveActionCount;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
