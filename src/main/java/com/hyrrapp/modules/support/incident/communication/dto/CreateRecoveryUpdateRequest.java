package com.hyrrapp.modules.support.incident.communication.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRecoveryUpdateRequest {

    @NotNull(message = "Incident ID is required")
    private Long incidentId;

    @NotBlank(message = "Incident reference is required")
    private String incidentReference;

    @NotBlank(message = "Recovery stage is required")
    private String recoveryStage;

    @NotBlank(message = "Recovery summary is required")
    private String summary;

    private String mitigationsConfirmed;

    private String remainingKnownIssues;

    @Builder.Default
    private String verificationStatus = "NOT_STARTED";

    private String verificationDetails;

    private LocalDateTime estimatedResolutionTime;

    @Builder.Default
    private boolean estimateExplicitlyUnknown = true;

    private String uncertaintyNotes;

    @Builder.Default
    private String visibility = "INTERNAL_ONLY";
}

