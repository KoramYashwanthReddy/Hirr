package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentDetailResponse {

    private Long id;
    private String incidentReference;
    private String title;
    private String summary;
    private String description;
    private String category;
    private String severity;
    private String priority;
    private String status;
    private String severityJustification;

    private LocalDateTime declaredAt;
    private String declaredById;
    private String declaredByName;
    private String declaredByEmail;
    private String declaredByRole;

    private String incidentCommanderId;
    private String incidentCommanderName;
    private String incidentCommanderEmail;
    private LocalDateTime incidentCommanderAssignedAt;

    private String originatingCaseId;
    private String originatingCaseReference;
    private String affectedService;

    private String resolutionSummary;
    private String resolutionType;
    private String resolvedById;
    private String resolvedByName;
    private LocalDateTime resolvedAt;

    private String closureNotes;
    private String closedById;
    private String closedByName;
    private LocalDateTime closedAt;

    private String cancellationReason;
    private String cancelledById;
    private String cancelledByName;
    private LocalDateTime cancelledAt;

    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Associated summaries
    private List<MajorIncidentCaseLinkResponse> linkedCases;
    private List<MajorIncidentTimelineEventResponse> recentTimeline;
    private List<MajorIncidentTaskResponse> activeTasks;
    private List<MajorIncidentNoteResponse> recentNotes;
    private List<MajorIncidentRelationshipResponse> relationships;
    private List<MajorIncidentAssignmentHistoryResponse> assignmentHistory;
}

