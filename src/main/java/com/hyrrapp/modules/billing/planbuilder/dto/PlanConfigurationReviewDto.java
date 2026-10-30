package com.hyrrapp.modules.billing.planbuilder.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanConfigurationReviewDto {
    private Long planId;
    private String planCode;
    private String planName;
    private boolean hasChanges;
    private int totalChanges;
    @Builder.Default
    private List<ConfigurationDiffItemDto> changes = new ArrayList<>();
    @Builder.Default
    private List<String> validationErrors = new ArrayList<>();
    @Builder.Default
    private List<String> validationWarnings = new ArrayList<>();
    private String subscribersImpactNotice;
}

