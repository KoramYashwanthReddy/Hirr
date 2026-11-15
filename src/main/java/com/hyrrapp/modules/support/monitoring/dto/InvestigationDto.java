package com.hyrrapp.modules.support.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestigationDto {
    private String investigationId;
    private String sourceModule;
    private String sourceRecordId;
    private String correlationId;
    private String status;
    private String severity;
    private String failureCategory;
    private String observedSymptoms;
    private String suspectedCause;
    private String confirmedRootCause;
    private String remediationSummary;
    private String resolutionSummary;
    private String assignedInvestigator;
    private String openedBy;
    private String resolvedBy;
    private String relatedTicketReference;
    private String relatedIncidentReference;
    private Long tenantId;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant resolvedAt;
    private List<InvestigationNoteDto> notes;
}

