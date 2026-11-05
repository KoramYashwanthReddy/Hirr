package com.hyrrapp.modules.automation.dto;

import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Result of a dry-run execution with strict side-effect prevention guarantees (Module 33).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowDryRunResultDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long workflowId;
    private String workflowName;
    private Integer workflowVersion;
    private EventType eventType;

    private boolean triggerMatched;
    private boolean conditionsMatched;

    @Builder.Default
    private List<ConditionEvaluationDetailDto> conditionDetails = new ArrayList<>();

    private ActionType proposedAction;
    private Map<String, Object> proposedActionPayload;

    @Builder.Default
    private List<String> simulatedSideEffects = new ArrayList<>();

    @Builder.Default
    private boolean prohibitedSideEffectsPrevented = true;

    private String overallStatus; // MATCHED, NOT_MATCHED, VALIDATION_FAILED, EMERGENCY_BLOCKED

    @Builder.Default
    private List<String> validationErrors = new ArrayList<>();

    private LocalDateTime evaluationTimestamp;
}

