package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRelationshipRiskRequest {

    @NotBlank(message = "title is required")
    private String title;

    @NotBlank(message = "description is required")
    private String description;

    @NotBlank(message = "riskCategory is required")
    private String riskCategory; // ADOPTION_CONCERN, SUPPORT_EXPERIENCE, COMMUNICATION_GAP, SUBSCRIPTION_CONTINUITY, RELATIONSHIP_ENGAGEMENT, OTHER

    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    private Long assignedOwnerId;

    private String assignedOwnerName;

    private LocalDateTime targetResolutionDate;

    private String mitigationPlan;
}

