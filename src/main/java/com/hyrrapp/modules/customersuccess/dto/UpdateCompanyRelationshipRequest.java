package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCompanyRelationshipRequest {
    private String relationshipStatus; // ACTIVE, AT_RISK, DORMANT, OFFBOARDED
    private String segment;
    private String tier;
    private String priority;
    private String healthStatus;
    private LocalDateTime nextFollowUpAt;
    private String relationshipSummary;
    private String currentObjectivesSummary;
    private String relationshipRisksSummary;
    private String internalOperationalNotes;
}

