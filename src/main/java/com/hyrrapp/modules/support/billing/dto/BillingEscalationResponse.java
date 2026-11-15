package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingEscalationResponse {
    private Long id;
    private String escalationReference;
    private Long caseId;
    private String escalationType;
    private String targetTeam;
    private String reason;
    private String blockerDetails;
    private String evidenceReferences;
    private String escalationStatus;
    private String resolutionNotes;
    private String escalatedById;
    private String escalatedByName;
    private String handledById;
    private String handledByName;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
}

