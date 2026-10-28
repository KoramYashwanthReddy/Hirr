package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import org.springframework.data.domain.Pageable;

/**
 * Service contract for Candidate-to-Job Matching & Compatibility Scoring (Module 16).
 * Delivers deterministic, explainable, multi-factor compatibility evaluation
 * for both candidate discovery and authorized recruiter requisition talent pools.
 */
public interface CandidateJobMatchingService {

    /**
     * Evaluates compatibility of the authenticated candidate against a specific job posting.
     *
     * @param principal authenticated candidate
     * @param jobId     target job posting ID
     * @return comprehensive compatibility response with 7-dimension breakdown and match explanations
     */
    JobCompatibilityResponseDto evaluateJobCompatibility(UserPrincipal principal, Long jobId);

    /**
     * Evaluates compatibility of a specific candidate against a job posting (authorized recruiter caller).
     *
     * @param principal   authenticated recruiter / hiring manager
     * @param jobId       target job posting ID
     * @param candidateId target candidate user ID
     * @return candidate recommendation DTO enriched with compatibility score and evidence breakdown
     */
    CandidateRecommendationDto evaluateCandidateForJob(UserPrincipal principal, Long jobId, Long candidateId);

    /**
     * High-performance in-memory candidate evaluation using pre-fetched batch collections.
     * Eliminates N+1 query loops across profiles, skills, experiences, educations, preferences, and applications.
     */
    CandidateRecommendationDto evaluateCandidateForJobInMemory(
            UserPrincipal principal,
            com.hyrrapp.modules.superadmin.entity.JobPosting job,
            com.hyrrapp.modules.auth.entity.User candidate,
            com.hyrrapp.modules.user.entity.UserProfile profile,
            java.util.List<com.hyrrapp.modules.user.entity.UserSkill> skills,
            java.util.List<com.hyrrapp.modules.user.entity.UserExperience> experiences,
            java.util.List<com.hyrrapp.modules.user.entity.UserEducation> educations,
            com.hyrrapp.modules.user.entity.UserJobPreference jobPref,
            com.hyrrapp.modules.user.entity.UserCareerGoal careerGoal,
            java.util.List<com.hyrrapp.modules.application.entity.JobApplication> applications
    );

    /**
     * Retrieves paginated, compatible active jobs for the authenticated candidate.
     *
     * @param principal authenticated candidate
     * @param pageable  pagination specification
     * @return paginated list of compatible jobs ranked by compatibility score
     */
    PageResponse<JobCompatibilityResponseDto> getCompatibleJobsForCandidate(UserPrincipal principal, Pageable pageable);

    /**
     * Retrieves paginated, compatible candidate pool for a specific job requisition (authorized recruiter caller).
     *
     * @param principal authenticated recruiter / hiring manager / company admin
     * @param jobId     target job posting ID
     * @param pageable  pagination specification
     * @return paginated list of ranked candidates with compatibility metrics and application status
     */
    PageResponse<CandidateRecommendationDto> getCompatibleCandidatesForJob(UserPrincipal principal, Long jobId, Pageable pageable);

    /**
     * Module 24: Conducts transparent, deterministic skills gap analysis for the authenticated candidate
     * and a specific eligible job posting. Separates required from preferred skills and reports missing skills
     * honestly as "Not listed in your profile".
     *
     * @param principal authenticated candidate
     * @param jobId     target job posting ID
     * @return structured skills gap analysis DTO
     */
    com.hyrrapp.modules.recommendation.dto.response.JobSkillsGapResponseDto getJobSkillsGap(UserPrincipal principal, Long jobId);
}
