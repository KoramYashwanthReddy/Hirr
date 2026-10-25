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
 * Cross-service request payload for validating candidate dynamic form submissions against published schema.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobFormSubmissionValidationRequest {
    private Long jobId;
    private Long formVersionId;
    @Builder.Default
    private Map<String, Object> answers = new HashMap<>();
}
