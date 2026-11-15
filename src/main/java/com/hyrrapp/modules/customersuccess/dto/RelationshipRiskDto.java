package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelationshipRiskDto {
    private String riskId;
    private String relationshipId;
    private Long companyId;
    private String title;
    private String description;
    private String riskCategory; // ADOPTION_CONCERN, SUPPORT_EXPERIENCE, COMMUNICATION_GAP, SUBSCRIPTION_CONTINUITY, RELATIONSHIP_ENGAGEMENT, OTHER
    private String severity; // LOW, MEDIUM, HIGH, CRITICAL
    private String status; // OPEN, IN_PROGRESS, MITIGATED, RESOLVED, ACCEPTED
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private LocalDateTime identifiedDate;
    private LocalDateTime targetResolutionDate;
    private String mitigationPlan;
    private String resolutionSummary;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

