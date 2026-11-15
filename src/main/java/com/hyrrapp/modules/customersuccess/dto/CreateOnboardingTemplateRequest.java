package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateOnboardingTemplateRequest {

    @NotBlank(message = "name is required")
    private String name;

    private String description;

    private String applicableSegment; // ALL, ENTERPRISE, MID_MARKET, SMB, STARTUP

    private String applicableCategory;

    private List<CreateTemplateMilestoneRequest> milestones;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateTemplateMilestoneRequest {
        @NotBlank(message = "title is required")
        private String title;
        private String description;
        private Integer displayOrder;
        private Boolean requiredFlag;
        private String defaultOwnerRole;
        private Integer offsetDays;
        private String category;
    }
}

