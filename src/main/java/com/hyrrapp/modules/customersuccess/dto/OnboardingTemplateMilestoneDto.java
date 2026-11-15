package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingTemplateMilestoneDto {
    private String milestoneDefId;
    private String templateId;
    private String title;
    private String description;
    private Integer displayOrder;
    private Boolean requiredFlag;
    private String defaultOwnerRole;
    private Integer offsetDays;
    private String category;
    private LocalDateTime createdAt;
}

