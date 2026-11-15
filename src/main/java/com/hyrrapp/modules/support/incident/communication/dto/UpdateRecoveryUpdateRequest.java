package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRecoveryUpdateRequest {

    private String recoveryStage;

    private String summary;

    private String mitigationsConfirmed;

    private String remainingKnownIssues;

    private String verificationStatus;

    private String verificationDetails;

    private LocalDateTime estimatedResolutionTime;

    private Boolean estimateExplicitlyUnknown;

    private String uncertaintyNotes;

    private String visibility;
}

