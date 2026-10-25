package com.hyrrapp.common.contract.form;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

/**
 * Cross-service validation result for candidate dynamic form answers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobFormValidationResultDto {
    private boolean valid;
    @Builder.Default
    private Map<String, String> errors = new HashMap<>();
    @Builder.Default
    private Map<String, Object> sanitizedAnswers = new HashMap<>();
}
