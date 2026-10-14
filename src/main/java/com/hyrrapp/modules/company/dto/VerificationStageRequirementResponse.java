package com.hyrrapp.modules.company.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationStageRequirementResponse {
    private String stageKey;
    private String stageName;
    private String description;
    private int sequenceOrder;
    @JsonProperty("isMandatory")
    private boolean isMandatory;
    @JsonProperty("isApplicable")
    private boolean isApplicable;
    private String applicabilityReason;
    private boolean prerequisitesMet;
    @Builder.Default
    private List<String> prerequisiteStageKeys = new ArrayList<>();
    @Builder.Default
    private List<String> missingPrerequisiteKeys = new ArrayList<>();
    @Builder.Default
    private List<String> requiredFields = new ArrayList<>();
    @Builder.Default
    private List<String> requiredEvidenceTypes = new ArrayList<>();
    @Builder.Default
    private Map<String, String> fieldValidationRules = new HashMap<>();
    private String instructions;
}
