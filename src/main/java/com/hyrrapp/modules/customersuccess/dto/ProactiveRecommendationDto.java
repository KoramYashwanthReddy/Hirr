package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProactiveRecommendationDto {
    private String recommendationId;
    private Long companyId;
    private String companyName;
    private String onboardingId;
    private String ruleId;
    private String ruleKey;
    private String triggerCategory;
    private String severity; // LOW, MEDIUM, HIGH, CRITICAL
    private LocalDateTime detectionDate;
    private String evidenceSummary;
    private String explanation;
    private String recommendedAction;
    private String status; // OPEN, ACKNOWLEDGED, IN_PROGRESS, RESOLVED, DISMISSED
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private String dismissalReason;
    private String resolutionNotes;
    private LocalDateTime resolvedAt;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

