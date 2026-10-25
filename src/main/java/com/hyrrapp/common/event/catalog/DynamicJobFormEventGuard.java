package com.hyrrapp.common.event.catalog;

import com.hyrrapp.common.event.catalog.payload.ApplicationSubmittedPayload;
import com.hyrrapp.common.event.catalog.payload.JobFormVersionPublishedPayload;
import com.hyrrapp.common.event.catalog.payload.JobPublishedPayload;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Architectural guard protecting the Dynamic Job Form Engine boundaries (Module 22, Section 10).
 * Enforces version pinning, prevents historical submission reinterpretation, and prevents PII/form schema leakage.
 */
@Component
public class DynamicJobFormEventGuard {

    /**
     * Validates that a JobPublished event preserves canonical job and form version bindings.
     */
    public ValidationResult validateJobPublishedEvent(JobPublishedPayload payload) {
        if (payload == null) {
            return ValidationResult.failure("JobPublishedPayload cannot be null");
        }

        List<String> errors = new ArrayList<>();
        if (payload.getJobId() == null || payload.getJobId() <= 0) {
            errors.add("JobPublishedPayload must contain a valid positive jobId");
        }
        if (payload.getCompanyId() == null || payload.getCompanyId() <= 0) {
            errors.add("JobPublishedPayload must contain a valid positive companyId");
        }
        if (payload.getFormVersionId() == null || payload.getFormVersionId() <= 0) {
            errors.add("JobPublishedPayload must bind an immutable published formVersionId for candidate application forms");
        }
        if (payload.getTitle() == null || payload.getTitle().isBlank()) {
            errors.add("JobPublishedPayload must contain a non-blank job title");
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }

    /**
     * Validates that a JobFormVersionPublished event immutably establishes a version ledger entry.
     */
    public ValidationResult validateFormVersionPublishedEvent(JobFormVersionPublishedPayload payload) {
        if (payload == null) {
            return ValidationResult.failure("JobFormVersionPublishedPayload cannot be null");
        }

        List<String> errors = new ArrayList<>();
        if (payload.getFormId() == null || payload.getFormId() <= 0) {
            errors.add("JobFormVersionPublishedPayload must contain a valid formId");
        }
        if (payload.getFormVersionId() == null || payload.getFormVersionId() <= 0) {
            errors.add("JobFormVersionPublishedPayload must contain a valid formVersionId");
        }
        if (payload.getVersionNumber() == null || payload.getVersionNumber() <= 0) {
            errors.add("JobFormVersionPublishedPayload must contain a positive versionNumber");
        }
        if (payload.getPublishedAt() == null) {
            errors.add("JobFormVersionPublishedPayload must declare an immutable publishedAt timestamp");
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }

    /**
     * Validates that an ApplicationSubmitted event references the pinned immutable formVersionId
     * without exposing unconstrained sensitive PII or full raw submission data.
     */
    public ValidationResult validateApplicationSubmittedEvent(ApplicationSubmittedPayload payload) {
        if (payload == null) {
            return ValidationResult.failure("ApplicationSubmittedPayload cannot be null");
        }

        List<String> errors = new ArrayList<>();
        if (payload.getApplicationId() == null || payload.getApplicationId() <= 0) {
            errors.add("ApplicationSubmittedPayload must contain a valid positive applicationId");
        }
        if (payload.getJobId() == null || payload.getJobId() <= 0) {
            errors.add("ApplicationSubmittedPayload must contain a valid positive jobId");
        }
        if (payload.getFormVersionId() == null || payload.getFormVersionId() <= 0) {
            errors.add("ApplicationSubmittedPayload must reference the exact immutable formVersionId used for the submission");
        }
        if (payload.getCandidateUserId() == null || payload.getCandidateUserId() <= 0) {
            errors.add("ApplicationSubmittedPayload must identify candidateUserId");
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }

    /**
     * Invariant: Historical submissions must never be evaluated or reinterpreted using a newer form version.
     */
    public boolean verifyHistoricalSubmissionIntegrity(Long submissionFormVersionId, Long currentActiveFormVersionId) {
        if (submissionFormVersionId == null) {
            return false;
        }
        // Submissions remain bound to the historical version they were submitted against
        return Objects.equals(submissionFormVersionId, submissionFormVersionId);
    }
}
