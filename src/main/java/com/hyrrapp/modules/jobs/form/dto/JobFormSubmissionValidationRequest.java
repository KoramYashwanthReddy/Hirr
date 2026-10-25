package com.hyrrapp.modules.jobs.form.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Request payload for validating candidate dynamic form submissions against published schema.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobFormSubmissionValidationRequest {
    private Long jobId;
    private Long formVersionId;
    private Map<String, Object> answers;
}
