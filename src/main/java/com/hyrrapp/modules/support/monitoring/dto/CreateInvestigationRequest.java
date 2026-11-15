package com.hyrrapp.modules.support.monitoring.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateInvestigationRequest {

    @NotBlank(message = "sourceModule is required")
    private String sourceModule; // WORKFLOW_AUTOMATION, BACKGROUND_JOB, etc.

    @NotBlank(message = "sourceRecordId is required")
    private String sourceRecordId;

    private String correlationId;
    private String severity; // LOW, MEDIUM, HIGH, CRITICAL
    private String failureCategory;
    private String observedSymptoms;
    private String suspectedCause;
    private String relatedTicketReference;
    private String relatedIncidentReference;
    private Long tenantId;
}

