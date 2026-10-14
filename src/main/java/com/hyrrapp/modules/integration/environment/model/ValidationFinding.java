package com.hyrrapp.modules.integration.environment.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidationFinding {
    private String field;
    private ValidationSeverity severity;
    private String ruleCode;
    private String message;
}
