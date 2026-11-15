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
public class TriggerDefinitionDto {
    private String triggerType;
    private String displayName;
    private String description;
    private String entityType;
    private List<String> supportedConditions;
    private List<String> supportedActions;
}

