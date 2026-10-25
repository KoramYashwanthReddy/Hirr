package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Candidate request payload when applying for a published job.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobApplicationSubmissionRequest {

    /**
     * Optional ID of the candidate's resume in user_documents.
     * If not provided, the candidate's primary active resume will be used.
     */
    private Long resumeDocumentId;

    /**
     * Optional version ID of the dynamic job form schema.
     */
    private Long formVersionId;

    /**
     * Candidate answers to the dynamic job form questions.
     * Validated against the published form version schema.
     */
    private Map<String, Object> formAnswers;

    /**
     * Optional candidate cover letter.
     */
    private String coverLetter;

    /**
     * Optional candidate submission notes or comments.
     */
    private String notes;
}
