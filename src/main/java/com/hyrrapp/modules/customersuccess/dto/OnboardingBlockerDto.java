package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingBlockerDto {
    private String blockerId;
    private String onboardingId;
    private String milestoneId;
    private Long companyId;
    private String category;
    private String description;
    private String severity;
    private String status;
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private String resolutionSummary;
    private LocalDateTime resolvedAt;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

