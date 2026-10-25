package com.hyrrapp.modules.jobs.form.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

/**
 * Result of validating candidate application dynamic form answers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobFormValidationResultDto {
    private boolean valid;
    @Builder.Default
    private Map<String, String> errors = new HashMap<>();
    @Builder.Default
    private Map<String, Object> sanitizedAnswers = new HashMap<>();
}
