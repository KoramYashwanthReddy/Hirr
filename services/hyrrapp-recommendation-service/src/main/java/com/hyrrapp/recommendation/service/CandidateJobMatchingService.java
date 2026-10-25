package com.hyrrapp.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.recommendation.dto.CandidateQualificationView;
import com.hyrrapp.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.recommendation.dto.JobCompatibilityResponseDto;
import com.hyrrapp.recommendation.dto.JobPostingCandidateView;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import org.springframework.data.domain.Pageable;

public interface CandidateJobMatchingService {

    JobCompatibilityResponseDto evaluateJobCompatibility(RecommendationPrincipal principal, Long jobId);

    CandidateRecommendationDto evaluateCandidateForJob(RecommendationPrincipal principal, Long jobId, Long candidateId);

    PageResponse<JobCompatibilityResponseDto> getCompatibleJobsForCandidate(RecommendationPrincipal principal, Pageable pageable);

    PageResponse<CandidateRecommendationDto> getCompatibleCandidatesForJob(RecommendationPrincipal principal, Long jobId, Pageable pageable);

    void registerJobPosting(JobPostingCandidateView job);

    void registerCandidateProfile(CandidateQualificationView candidate);

    void removeJobPosting(Long jobId);

    JobPostingCandidateView getJobPosting(Long jobId);

    java.util.Map<Long, JobPostingCandidateView> getAllJobPostings();
}
