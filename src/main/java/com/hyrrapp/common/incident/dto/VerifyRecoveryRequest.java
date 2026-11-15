package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerifyRecoveryRequest {

    private Boolean threatContained;

    private Boolean vulnerabilitiesMitigated;

    private Boolean credentialsAddressed;

    private Boolean permissionsReviewed;

    private Boolean cleanupCompleted;

    private Boolean monitoringActive;

    private String remainingRisks;

    private List<String> checklistNotes;
}

