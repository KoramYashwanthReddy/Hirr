package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelationshipHealthAssessmentDto {
    private String assessmentId;
    private String relationshipId;
    private Long companyId;
    private String healthStatus; // HEALTHY, NEEDS_ATTENTION, AT_RISK, CRITICAL, UNKNOWN
    private String assessmentSource; // MANUAL, RULE_DERIVED, SYSTEM_AGGREGATED
    private String assessmentSummary;
    private String contributingFactors;
    private String recommendedFollowUp;
    private Long assessedById;
    private String assessedByName;
    private LocalDateTime assessedAt;
    private LocalDateTime createdAt;
}

