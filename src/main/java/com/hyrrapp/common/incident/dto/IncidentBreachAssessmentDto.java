package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentBreachAssessmentDto {
    private Long id;
    private String assessmentId;
    private String incidentReference;
    private String breachStatus;
    private String affectedDataCategories;
    private Integer estimatedAccountsAffected;
    private String affectedTenantIds;
    private String exposureMechanism;
    private Boolean exfiltrationConfirmed;
    private String potentialConsequences;
    private String assessedBy;
    private Instant assessmentTimestamp;
    private String mitigatingControls;
    private Boolean notificationReviewRequired;
}

