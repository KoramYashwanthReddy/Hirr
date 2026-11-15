package com.hyrrapp.modules.jobs.responsiveness.classification;

import com.hyrrapp.modules.application.entity.JobApplication;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MeaningfulResponseClassifierService {

    /**
     * Extracts and validates all qualifying recruiter response events for an application,
     * ordered chronologically ascending.
     */
    List<QualifyingResponseEvent> extractQualifyingResponses(JobApplication application, LocalDateTime submissionTime);

    /**
     * Finds the earliest qualifying recruiter response event for an application.
     */
    Optional<QualifyingResponseEvent> findFirstMeaningfulResponse(JobApplication application, LocalDateTime submissionTime);

    /**
     * Checks if an application has received at least one qualifying recruiter response.
     */
    boolean hasMeaningfulResponse(JobApplication application, LocalDateTime submissionTime);
}

