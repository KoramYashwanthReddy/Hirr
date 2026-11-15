package com.hyrrapp.modules.candidate.matching;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.JobPosting;

public interface CandidateJobMatchingInputService {

    /**
     * Prepares normalized candidate matching profile from authoritative candidate repositories.
     * Computes continuous non-overlapping experience, canonicalizes skills, and evaluates highest qualification.
     */
    CandidateMatchingProfileDto buildCandidateMatchingProfile(Long candidateUserId);

    /**
     * Extracts normalized job matching requirements using canonical JobRequirementsService (Module 18).
     */
    JobMatchingRequirementsDto buildJobMatchingRequirements(Long jobId);

    /**
     * Prepares candidate-to-job matching input for the authenticated candidate and target job.
     * Enforces privacy and ownership checks.
     */
    CandidateJobMatchingInputDto prepareMatchingInput(UserPrincipal principal, Long jobId);

    /**
     * Prepares candidate-to-job matching input for authorized recruiters or internal matching pipelines.
     */
    CandidateJobMatchingInputDto prepareMatchingInput(Long candidateUserId, Long jobId);

    /**
     * In-memory matching input preparation for high-throughput batch operations.
     */
    CandidateJobMatchingInputDto prepareMatchingInput(CandidateMatchingProfileDto candidateProfile, JobPosting jobPosting);
}

