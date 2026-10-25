package com.hyrrapp.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.recommendation.entity.UserSavedJob;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

public interface RecommendationFeedService {

    PageResponse<JobRecommendationDto> getPersonalizedJobs(
            RecommendationPrincipal principal,
            String query,
            String location,
            String employmentType,
            String workArrangement,
            BigDecimal minimumSalary,
            BigDecimal maximumSalary,
            Integer minScore,
            Boolean excludeApplied,
            Pageable pageable
    );

    PageResponse<JobRecommendationDto> getSimilarJobs(Long jobId, Pageable pageable);

    PageResponse<JobRecommendationDto> getAlternativeJobs(Long jobId, Pageable pageable);

    UserSavedJob saveJob(RecommendationPrincipal principal, Long jobId);

    void unsaveJob(RecommendationPrincipal principal, Long jobId);

    Page<UserSavedJob> getSavedJobs(RecommendationPrincipal principal, Pageable pageable);
}
