package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentRecoveryUpdateResponse {

    private Long id;
    private String recoveryUpdateReference;
    private Long incidentId;
    private String incidentReference;
    private String recoveryStage;
    private String summary;
    private String mitigationsConfirmed;
    private String remainingKnownIssues;
    private String verificationStatus;
    private String verificationDetails;
    private LocalDateTime estimatedResolutionTime;
    private Boolean isEstimateExplicitlyUnknown;
    private String uncertaintyNotes;
    private String visibility;
    private String status;
    private String authorUserId;
    private String authorName;
    private LocalDateTime publishedAt;
    private String publishedByUserId;
    private String publishedByName;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

