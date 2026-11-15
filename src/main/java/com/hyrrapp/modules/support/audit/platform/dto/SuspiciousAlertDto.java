package com.hyrrapp.modules.support.audit.platform.dto;

import lombok.*;
import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuspiciousAlertDto {

    private String alertId;
    private String ruleId;
    private String ruleName;
    private String severity;
    private String status;
    private String actorEmail;
    private String companyScope;
    private List<String> triggeringEventIds;
    private String detectionDetails;
    private String assignedInvestigator;
    private String resolutionSummary;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant resolvedAt;
}

