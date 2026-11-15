package com.hyrrapp.modules.support.sla.compliance.investigation.dto;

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
public class BreachInvestigationDto {

    private String id;
    private String breachId;
    private String ticketReference;
    private String companyId;
    private InvestigationStatus status;
    private Long assignedInvestigatorId;
    private String assignedInvestigatorName;
    private String summary;
    private BreachCauseClassification causeClassification;
    private String findings;
    private List<String> evidenceReferences;
    private Long reviewerId;
    private String reviewerName;
    private ReviewDecision reviewDecision;
    private String reviewNotes;
    private Instant reviewedAt;
    private Instant openedAt;
    private Instant completedAt;
    private Instant cancelledAt;
    private Instant createdAt;
    private Instant updatedAt;
    private long version;
}

