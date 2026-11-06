package com.hyrrapp.modules.resumeintelligence.alignment.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.alignment.dto.EligibleJobSummaryDto;
import com.hyrrapp.modules.resumeintelligence.alignment.dto.ResumeJobAlignmentResultDto;

import java.util.List;

/**
 * Module 22: Resume-to-Job Requirement Alignment & Skills Gap Analysis Service.
 */
public interface ResumeJobAlignmentService {

    /**
     * Analyzes requirement alignment for the authenticated candidate (or target candidate for authorized recruiter).
     *
     * @param principal authenticated user principal
     * @param jobId target job posting ID
     * @param documentId optional specific resume document ID (if null, uses confirmed profile or primary resume)
     * @param targetCandidateId optional target candidate ID (for authorized recruiter callers)
     * @return comprehensive alignment and gap analysis result
     */
    ResumeJobAlignmentResultDto analyzeAlignment(UserPrincipal principal, Long jobId, Long documentId, Long targetCandidateId);

    /**
     * Retrieves active, published jobs eligible for requirement alignment evaluation.
     *
     * @param principal authenticated user principal
     * @param query optional search keyword
     * @param limit maximum jobs to return
     * @return list of eligible job summaries
     */
    List<EligibleJobSummaryDto> getEligibleJobs(UserPrincipal principal, String query, int limit);

    /**
     * Recruiter-specific requirement alignment analysis with strict company ownership and candidate visibility enforcement.
     *
     * @param principal authenticated recruiter principal
     * @param jobId requisition ID
     * @param candidateId candidate ID
     * @return alignment analysis respecting privacy boundaries
     */
    ResumeJobAlignmentResultDto analyzeCandidateAlignmentForRecruiter(UserPrincipal principal, Long jobId, Long candidateId);
}

