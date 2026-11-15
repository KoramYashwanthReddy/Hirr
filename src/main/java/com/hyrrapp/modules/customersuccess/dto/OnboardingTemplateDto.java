package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingTemplateDto {
    private String templateId;
    private String name;
    private String description;
    private String applicableSegment;
    private String applicableCategory;
    private String status;
    private Integer version;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<OnboardingTemplateMilestoneDto> milestones;
}

