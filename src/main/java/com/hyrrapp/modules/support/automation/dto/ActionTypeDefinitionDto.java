package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActionTypeDefinitionDto {
    private String actionType;
    private String displayName;
    private String description;
    private Map<String, String> parameterSchema; // paramName -> dataType
    private List<String> requiredParameters;
    private boolean reversible;
}

