package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyOnboardingDto {
    private String onboardingId;
    private Long companyId;
    private String companyName;
    private String relationshipId;
    private String templateId;
    private String templateName;
    private Integer templateVersion;
    private String status; // NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private LocalDateTime startDate;
    private LocalDateTime targetCompletionDate;
    private LocalDateTime completedAt;
    private Integer progressPercentage;
    private int requiredMilestonesTotal;
    private int requiredMilestonesCompleted;
    private int blockedMilestonesCount;
    private String blockerSummary;
    private String cancellationReason;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<CompanyOnboardingMilestoneDto> milestones;
}

