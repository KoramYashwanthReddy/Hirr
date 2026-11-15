package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationMetadataRegistryDto {
    private List<TriggerDefinitionDto> supportedTriggers;
    private List<ConditionFieldDefinitionDto> allowlistedFields;
    private List<String> supportedOperators;
    private List<ActionTypeDefinitionDto> supportedActions;
    private List<String> conflictPolicies;
    private List<String> executionModes;
}

