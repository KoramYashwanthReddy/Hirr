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
public class ConditionFieldDefinitionDto {
    private String fieldName;
    private String displayName;
    private String dataType; // STRING, NUMBER, ENUM, BOOLEAN, ARRAY
    private List<String> allowedOperators;
    private List<String> allowedValues; // For enum or specific options
}

