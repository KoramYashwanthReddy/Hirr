package com.hyrrapp.modules.application.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
@JsonIgnoreProperties(ignoreUnknown = true)
public class JobApplicationSubmissionRequest {

    /**
     * Optional ID of the candidate's resume in user_documents.
     * If not provided, the candidate's primary active resume will be used.
     */
    @JsonAlias({"resumeId", "resumeDocumentId", "resume_id", "resume_document_id"})
    private Long resumeDocumentId;

    /**
     * Optional version ID of the dynamic job form schema.
     */
    @JsonAlias({"formVersionId", "form_version_id"})
    private Long formVersionId;

    /**
     * Candidate answers to the dynamic job form questions.
     * Validated against the published form version schema.
     */
    @JsonAlias({"answers", "formAnswers", "form_answers"})
    private Map<String, Object> formAnswers;

    /**
     * Optional candidate cover letter.
     */
    @JsonAlias({"coverLetter", "cover_letter"})
    private String coverLetter;

    /**
     * Optional candidate submission notes or comments.
     */
    private String notes;

    /**
     * Optional referral token associated with this job application submission.
     */
    @JsonAlias({"referralToken", "referral_token", "ref"})
    private String referralToken;

    public void setResumeDocumentId(Object value) {
        if (value instanceof Number n) {
            this.resumeDocumentId = n.longValue();
        } else if (value instanceof String s && !s.isBlank()) {
            try {
                this.resumeDocumentId = Long.parseLong(s.trim());
            } catch (NumberFormatException ignored) {
                this.resumeDocumentId = null;
            }
        } else {
            this.resumeDocumentId = null;
        }
    }

    public void setResumeId(Object value) {
        setResumeDocumentId(value);
    }

    public void setAnswers(Map<String, Object> answers) {
        this.formAnswers = answers;
    }
}
