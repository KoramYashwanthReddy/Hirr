package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecutiveComplaintResponse {

    private Long id;
    private String complaintReference;
    private String caseId;
    private String caseReference;
    private Long escalationId;
    private String escalationReference;
    private Long companyId;
    private String companyName;
    private String customerContactName;
    private String customerContactEmail;
    private String customerContactTitle;
    private String category;
    private String categoryDetails;
    private String intakeSource;
    private LocalDateTime dateReceived;
    private String subject;
    private String summary;
    private String detailedDescription;
    private String requestedOutcome;
    private String confidentialityLevel;
    private String status;
    private String assignedManagerId;
    private String assignedManagerName;
    private String assignedManagerEmail;
    private String outcomeType;
    private String outcomeSummary;
    private String resolutionSummary;
    private LocalDateTime resolvedAt;
    private String resolvedById;
    private String resolvedByName;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<EscalationNoteResponse> notes;
    private List<EscalationDecisionResponse> decisions;
}

