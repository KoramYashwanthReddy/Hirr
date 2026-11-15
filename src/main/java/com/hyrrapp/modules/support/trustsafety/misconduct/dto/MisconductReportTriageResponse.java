package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MisconductReportTriageResponse {

    private Long id;
    private String reportReference;
    private Long reporterUserId;
    private String reporterEmail;
    private String reporterRole;
    private String reportType;
    private String reportCategory;
    private String targetType;
    private Long targetId;
    private String targetName;
    private String description;
    private LocalDateTime incidentDate;
    private String incidentContext;
    private String status;
    private String userVisibleStatus;
    private String priority;
    private String urgencyIndicator;
    private String urgencyRationale;
    private Boolean requiresConfidentialityHandling;
    private Boolean goodFaithConfirmed;
    private String evidenceReferenceUrl;
    private String evidenceNotes;
    private String assignedInvestigatorId;
    private String assignedInvestigatorName;
    private Long investigationId;
    private String investigationReference;
    private Long module72InvestigationId;
    private Boolean isDuplicate;
    private Long duplicateOfReportId;
    private String safeClosureSummary;
    private LocalDateTime closedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Associated objects
    private List<TriageDecisionResponse> triageDecisions;
    private List<ReportInfoRequestResponse> infoRequests;
    private List<MisconductRecommendationResponse> recommendations;
    private List<ReportNoteResponse> notes;
}

