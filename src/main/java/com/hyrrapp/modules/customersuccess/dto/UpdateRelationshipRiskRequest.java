package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRelationshipRiskRequest {
    private String title;
    private String description;
    private String severity;
    private String status; // OPEN, IN_PROGRESS, MITIGATED, RESOLVED, ACCEPTED
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private LocalDateTime targetResolutionDate;
    private String mitigationPlan;
    private String resolutionSummary;
}

