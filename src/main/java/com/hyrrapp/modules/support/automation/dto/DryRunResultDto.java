package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DryRunResultDto {

    private String ruleId;
    private int versionNumber;
    private String targetEntityReference;
    private boolean matched;
    private String evaluationSummary;

    @Builder.Default
    private List<String> matchedConditions = new ArrayList<>();

    @Builder.Default
    private List<String> unmatchedConditions = new ArrayList<>();

    @Builder.Default
    private List<AutomationActionDto> proposedActions = new ArrayList<>();

    @Builder.Default
    private List<AutomationActionDto> skippedActions = new ArrayList<>();

    @Builder.Default
    private List<String> validationErrors = new ArrayList<>();
}

