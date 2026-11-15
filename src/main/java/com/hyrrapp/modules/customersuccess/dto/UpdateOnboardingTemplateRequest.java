package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateOnboardingTemplateRequest {
    private String name;
    private String description;
    private String applicableSegment;
    private String applicableCategory;
    private String status; // DRAFT, PUBLISHED, RETIRED
}

