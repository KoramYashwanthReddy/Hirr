package com.hyrrapp.modules.company.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowStageDefinitionDto {
    private Long id;
    private String stageKey;
    private String stageName;
    private String description;
    private int displayOrder;
    @JsonProperty("isMandatory")
    private boolean isMandatory;
    private String applicabilityRule; // ALL, GST_REGISTERED, INDIA_ENTITY, etc.
    @JsonProperty("isApplicable")
    private Boolean isApplicable;
    private String applicabilityReason;
    private List<String> prerequisiteStageKeys;
    private List<String> requiredFields;
    private List<String> requiredEvidenceTypes;
    private boolean autoReview;
    private String helpText;
}
