package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCommunicationResponse {

    private Long id;
    private String communicationReference;
    private Long incidentId;
    private String incidentReference;
    private String incidentSeverity;
    private String incidentStatus;
    private String communicationType;
    private String title;
    private String messageBody;
    private String intendedAudience;
    private String visibility;
    private String lifecycleStatus;
    private Integer currentVersion;
    private String authorUserId;
    private String authorName;
    private String authorEmail;
    private String authorRole;
    private String approverUserId;
    private String approverName;
    private String approverEmail;
    private LocalDateTime approvedAt;
    private String approvalNotes;
    private String rejectionReason;
    private String publisherUserId;
    private String publisherName;
    private LocalDateTime publishedAt;
    private LocalDateTime scheduledPublishAt;
    private LocalDateTime withdrawnAt;
    private String withdrawnByUserId;
    private String withdrawnByName;
    private String withdrawalReason;
    private Boolean isCorrected;
    private Long correctedByCommunicationId;
    private String correctedCommunicationReference;
    private String correctionSummary;
    private LocalDateTime estimatedNextUpdateAt;
    private String serviceStatusImpact;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<IncidentCommunicationVersionResponse> versions;
    private List<IncidentCommunicationApprovalResponse> approvals;
    private List<IncidentCommunicationDeliveryRecordResponse> deliveryRecords;
}

