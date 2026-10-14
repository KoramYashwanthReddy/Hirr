package com.hyrrapp.modules.company.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StageExecutionDto {
    private Long id;
    private String stageKey;
    private String stageName;
    private String description;
    private int sequenceOrder;
    private String status; // LOCKED, NOT_STARTED, IN_PROGRESS, READY_FOR_SUBMISSION, SUBMITTED, UNDER_REVIEW, COMPLETED, ACTION_REQUIRED, NOT_APPLICABLE, CANCELLED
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
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
    private String reviewNotes;
    private String reviewerName;
    private String stageData;
    private Map<String, Object> stageDataMap;
    private boolean canStart;
    private boolean canSubmit;
    @Builder.Default
    private List<Map<String, Object>> evidenceMetadata = new ArrayList<>();
    @Builder.Default
    private List<Map<String, Object>> reviews = new ArrayList<>();
}
