package com.hyrrapp.modules.support.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfigurationValidationResultDto {
    private String configId;
    private int revision;
    private boolean valid;
    private int errorCount;
    private int warningCount;
    private List<ValidationErrorDetailDto> issues;
    private String validationHash;
    private Instant validatedAt;
    private String summary;
}

