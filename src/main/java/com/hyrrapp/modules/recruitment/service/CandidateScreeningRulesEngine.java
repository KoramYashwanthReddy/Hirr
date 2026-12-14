package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.recruitment.dto.CandidateScreeningEvaluationResultDto;
import com.hyrrapp.modules.recruitment.document.ScreeningCriteriaSnapshot;

/**
 * Deterministic qualification rules engine evaluating candidate profiles and application submissions
 * against canonical job screening criteria.
 */
public interface CandidateScreeningRulesEngine {

    /**
     * Evaluates an application against active screening criteria for its associated job.
     */
    CandidateScreeningEvaluationResultDto evaluateApplication(Long applicationId);

    /**
     * Evaluates an application against explicit screening criteria and candidate profile data.
     */
    CandidateScreeningEvaluationResultDto evaluateCandidateAgainstCriteria(
            JobApplication application,
            ScreeningCriteriaSnapshot criteria,
            CandidateProfileDto candidateProfile
    );
}

