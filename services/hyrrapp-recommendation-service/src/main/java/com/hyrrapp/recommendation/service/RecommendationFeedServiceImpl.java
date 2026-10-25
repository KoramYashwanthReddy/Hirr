package com.hyrrapp.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.recommendation.dto.JobCompatibilityResponseDto;
import com.hyrrapp.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.recommendation.entity.UserSavedJob;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import com.hyrrapp.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationFeedServiceImpl implements RecommendationFeedService {

    private final CandidateJobMatchingService matchingService;
    private final UserSavedJobRepository savedJobRepository;
    private final RecommendationFeedbackRepository feedbackRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobRecommendationDto> getPersonalizedJobs(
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
    ) {
        Long userId = principal.getId();

        // 1. Get Suppressed target job IDs from feedback (Dismissed / Not Interested)
        Set<Long> suppressedIds = feedbackRepository.findSuppressedTargetIds(userId, RecommendationCategory.JOBS);

        // 2. Fetch matched jobs from matching service
        PageResponse<JobCompatibilityResponseDto> compatibleJobs = matchingService.getCompatibleJobsForCandidate(principal, pageable);

        List<JobRecommendationDto> filtered = new ArrayList<>();
        Set<Long> savedJobIds = new HashSet<>();
        savedJobRepository.findByUserId(userId).forEach(s -> savedJobIds.add(s.getJobId()));

        for (JobCompatibilityResponseDto c : compatibleJobs.getContent()) {
            if (suppressedIds != null && suppressedIds.contains(c.getJobId())) {
                continue; // Suppressed by candidate feedback
            }

            if (minScore != null && (c.getCompatibilityScore() == null || c.getCompatibilityScore() < minScore)) {
                continue; // Threshold filter
            }

            if (location != null && !location.isBlank() && c.getLocation() != null
                    && !c.getLocation().toLowerCase().contains(location.toLowerCase())) {
                continue;
            }

            if (employmentType != null && !employmentType.isBlank() && c.getEmploymentType() != null
                    && !c.getEmploymentType().equalsIgnoreCase(employmentType)) {
                continue;
            }

            if (workArrangement != null && !workArrangement.isBlank() && c.getWorkArrangement() != null
                    && !c.getWorkArrangement().equalsIgnoreCase(workArrangement)) {
                continue;
            }

            if (query != null && !query.isBlank()) {
                String q = query.toLowerCase();
                boolean matchesTitle = c.getJobTitle() != null && c.getJobTitle().toLowerCase().contains(q);
                boolean matchesCompany = c.getCompanyName() != null && c.getCompanyName().toLowerCase().contains(q);
                if (!matchesTitle && !matchesCompany) {
                    continue;
                }
            }

            boolean isSaved = savedJobIds.contains(c.getJobId());

            filtered.add(JobRecommendationDto.builder()
                    .id(UUID.randomUUID().toString())
                    .jobId(c.getJobId())
                    .title(c.getJobTitle())
                    .companyName(c.getCompanyName())
                    .companyDomain(c.getCompanyDomain())
                    .location(c.getLocation())
                    .workMode(c.getWorkArrangement())
                    .employmentType(c.getEmploymentType())
                    .experienceLevel(c.getExperienceLevel())
                    .salaryRange(c.getSalaryRange())
                    .matchScore(c.getCompatibilityScore() != null ? (int) Math.round(c.getCompatibilityScore()) : 0)
                    .compatibilityLevel(c.getCompatibilityLevel())
                    .explanation(c.getOverallExplanation())
                    .requiredSkills(c.getMatchedRequiredSkills())
                    .matchedSkills(c.getMatchedRequiredSkills())
                    .matchHighlights(c.getKeyStrengths())
                    .isSaved(isSaved)
                    .hasApplied(Boolean.TRUE.equals(c.getHasApplied()))
                    .recommendedAt(LocalDateTime.now())
                    .build());
        }

        int total = filtered.size();
        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), total);
        List<JobRecommendationDto> pageContent = (start < total) ? filtered.subList(start, end) : Collections.emptyList();
        int totalPages = (int) Math.ceil((double) total / Math.max(1, pageable.getPageSize()));

        return PageResponse.<JobRecommendationDto>builder()
                .content(pageContent)
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(total)
                .totalPages(totalPages)
                .first(pageable.getPageNumber() == 0)
                .last(pageable.getPageNumber() >= totalPages - 1)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobRecommendationDto> getSimilarJobs(Long jobId, Pageable pageable) {
        // Return similar recommendations
        return PageResponse.<JobRecommendationDto>builder()
                .content(Collections.emptyList())
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(0)
                .totalPages(0)
                .first(true)
                .last(true)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobRecommendationDto> getAlternativeJobs(Long jobId, Pageable pageable) {
        return PageResponse.<JobRecommendationDto>builder()
                .content(Collections.emptyList())
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(0)
                .totalPages(0)
                .first(true)
                .last(true)
                .build();
    }

    @Override
    @Transactional
    public UserSavedJob saveJob(RecommendationPrincipal principal, Long jobId) {
        Long userId = principal.getId();
        Optional<UserSavedJob> existing = savedJobRepository.findByUserIdAndJobId(userId, jobId);
        if (existing.isPresent()) {
            return existing.get();
        }

        UserSavedJob saved = UserSavedJob.builder()
                .userId(userId)
                .jobId(jobId)
                .build();

        return savedJobRepository.save(saved);
    }

    @Override
    @Transactional
    public void unsaveJob(RecommendationPrincipal principal, Long jobId) {
        savedJobRepository.deleteByUserIdAndJobId(principal.getId(), jobId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserSavedJob> getSavedJobs(RecommendationPrincipal principal, Pageable pageable) {
        return savedJobRepository.findByUserIdOrderByCreatedAtDesc(principal.getId(), pageable);
    }
}
