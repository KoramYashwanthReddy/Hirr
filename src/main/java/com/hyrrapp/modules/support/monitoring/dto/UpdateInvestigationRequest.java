package com.hyrrapp.modules.support.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateInvestigationRequest {
    private String status; // INVESTIGATING, MITIGATION_IN_PROGRESS, etc.
    private String severity;
    private String failureCategory;
    private String assignedInvestigator;
    private String suspectedCause;
    private String confirmedRootCause;
    private String remediationSummary;
    private String relatedTicketReference;
    private String relatedIncidentReference;
}

