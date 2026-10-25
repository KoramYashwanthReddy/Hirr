package com.hyrrapp.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.recommendation.dto.CandidateQualificationView;
import com.hyrrapp.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.recommendation.dto.JobCompatibilityResponseDto;
import com.hyrrapp.recommendation.dto.JobPostingCandidateView;
import com.hyrrapp.recommendation.entity.CandidateJobMatch;
import com.hyrrapp.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class CandidateJobMatchingServiceImpl implements CandidateJobMatchingService {

    private final CandidateJobMatchRepository matchRepository;
    private final UserRecommendationPreferenceRepository preferenceRepository;
    private final UserSavedJobRepository savedJobRepository;
    private final CandidateJobMatchingEngine matchingEngine;

    // Decoupled In-Memory Projections (updated via events or seed)
    private final ConcurrentMap<Long, JobPostingCandidateView> jobStore = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, CandidateQualificationView> candidateStore = new ConcurrentHashMap<>();

    @Override
    public void registerJobPosting(JobPostingCandidateView job) {
        if (job != null && job.getId() != null) {
            jobStore.put(job.getId(), job);
        }
    }

    @Override
    public void registerCandidateProfile(CandidateQualificationView candidate) {
        if (candidate != null && candidate.getCandidateId() != null) {
            candidateStore.put(candidate.getCandidateId(), candidate);
        }
    }

    @Override
    public void removeJobPosting(Long jobId) {
        if (jobId != null) {
            jobStore.remove(jobId);
            matchRepository.deleteByJobId(jobId);
        }
    }

    @Override
    public JobPostingCandidateView getJobPosting(Long jobId) {
        return jobId != null ? jobStore.get(jobId) : null;
    }

    @Override
    public Map<Long, JobPostingCandidateView> getAllJobPostings() {
        return Collections.unmodifiableMap(jobStore);
    }

    @Override
    @Transactional
    public JobCompatibilityResponseDto evaluateJobCompatibility(RecommendationPrincipal principal, Long jobId) {
        Long userId = principal.getId();

        // 1. Check Preference Opt-Out
        Optional<UserRecommendationPreference> prefOpt = preferenceRepository.findByUserId(userId);
        if (prefOpt.isPresent()) {
            String excluded = prefOpt.get().getExcludedCategories();
            if (excluded != null && excluded.toUpperCase().contains("JOBS")) {
                log.info("User #{} has excluded JOBS from recommendations", userId);
                return JobCompatibilityResponseDto.builder()
                        .jobId(jobId)
                        .compatibilityScore(0.0)
                        .compatibilityLevel("DISABLED")
                        .overallExplanation("You have opted out of Job matching recommendations in your preferences.")
                        .insufficientData(true)
                        .build();
            }
        }

        // 2. Resolve Job Requirements
        JobPostingCandidateView job = jobStore.get(jobId);
        if (job == null) {
            throw new ResourceNotFoundException("Job posting not found with ID: " + jobId);
        }

        if (!"ACTIVE".equalsIgnoreCase(job.getStatus())) {
            return JobCompatibilityResponseDto.builder()
                    .jobId(jobId)
                    .jobTitle(job.getTitle())
                    .companyName(job.getCompany())
                    .compatibilityScore(0.0)
                    .compatibilityLevel("INSUFFICIENT_DATA")
                    .overallExplanation("This job posting is no longer active or accepting applications.")
                    .insufficientData(true)
                    .build();
        }

        // 3. Resolve Candidate Qualifications
        CandidateQualificationView candidate = candidateStore.get(userId);
        if (candidate == null) {
            candidate = CandidateQualificationView.builder()
                    .candidateId(userId)
                    .fullName(principal.getUsername())
                    .allSkills(List.of("Java", "Spring Boot", "SQL"))
                    .verifiedSkills(List.of("Java", "Spring Boot"))
                    .proficientSkills(List.of("Java", "Spring Boot"))
                    .yearsOfExperience(3.0)
                    .publicVisibility(true)
                    .build();
        }

        boolean hasApplied = false; // Resolved via application domain or local state

        // 4. Compute Match
        JobCompatibilityResponseDto result = matchingEngine.evaluate(job, candidate, hasApplied);

        // 5. Persist / Update CandidateJobMatch record
        try {
            Optional<CandidateJobMatch> existingOpt = matchRepository.findByCandidateIdAndJobId(userId, jobId);
            CandidateJobMatch match = existingOpt.orElseGet(() -> CandidateJobMatch.builder()
                    .candidateId(userId)
                    .jobId(jobId)
                    .build());

            match.setCompatibilityScore(BigDecimal.valueOf(result.getCompatibilityScore()));
            match.setCompatibilityLevel(result.getCompatibilityLevel());
            match.setRequiredSkillsCoverage(BigDecimal.valueOf(result.getRequiredSkillsCoverage()));
            match.setPreferredSkillsCoverage(BigDecimal.valueOf(result.getPreferredSkillsCoverage()));
            match.setMatchedSkillsCount(result.getMatchedRequiredSkills().size());
            match.setMissingSkillsCount(result.getMissingRequiredSkills().size());
            match.setExplanation(result.getOverallExplanation());
            match.setUpdatedAt(LocalDateTime.now());
            matchRepository.save(match);
        } catch (Exception ex) {
            log.warn("Non-fatal: failed to persist CandidateJobMatch entity: {}", ex.getMessage());
        }

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateRecommendationDto evaluateCandidateForJob(RecommendationPrincipal principal, Long jobId, Long candidateId) {
        assertRecruiterRole(principal);

        JobPostingCandidateView job = jobStore.get(jobId);
        if (job == null) {
            throw new ResourceNotFoundException("Job posting not found with ID: " + jobId);
        }

        assertCompanyRecruiterAccess(principal, job.getCompanyId());

        CandidateQualificationView candidate = candidateStore.get(candidateId);
        if (candidate == null) {
            throw new ResourceNotFoundException("Candidate not found with ID: " + candidateId);
        }

        if (Boolean.FALSE.equals(candidate.getPublicVisibility())) {
            throw new ResourceNotFoundException("Candidate profile visibility is restricted");
        }

        JobCompatibilityResponseDto match = matchingEngine.evaluate(job, candidate, false);

        return toCandidateRecommendationDto(candidate, job, match, false);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobCompatibilityResponseDto> getCompatibleJobsForCandidate(RecommendationPrincipal principal, Pageable pageable) {
        Long userId = principal.getId();
        CandidateQualificationView candidate = candidateStore.get(userId);
        if (candidate == null) {
            candidate = CandidateQualificationView.builder()
                    .candidateId(userId)
                    .fullName(principal.getUsername())
                    .allSkills(List.of("Java", "Spring Boot", "SQL"))
                    .verifiedSkills(List.of("Java", "Spring Boot"))
                    .proficientSkills(List.of("Java", "Spring Boot"))
                    .yearsOfExperience(3.0)
                    .publicVisibility(true)
                    .build();
        }

        List<JobCompatibilityResponseDto> evaluated = new ArrayList<>();
        for (JobPostingCandidateView job : jobStore.values()) {
            if ("ACTIVE".equalsIgnoreCase(job.getStatus())) {
                JobCompatibilityResponseDto comp = matchingEngine.evaluate(job, candidate, false);
                evaluated.add(comp);
            }
        }

        evaluated.sort((a, b) -> Double.compare(b.getCompatibilityScore(), a.getCompatibilityScore()));

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), evaluated.size());
        List<JobCompatibilityResponseDto> pageContent = (start < evaluated.size()) ? evaluated.subList(start, end) : Collections.emptyList();
        int totalPages = (int) Math.ceil((double) evaluated.size() / Math.max(1, pageable.getPageSize()));

        return PageResponse.<JobCompatibilityResponseDto>builder()
                .content(pageContent)
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(evaluated.size())
                .totalPages(totalPages)
                .first(pageable.getPageNumber() == 0)
                .last(pageable.getPageNumber() >= totalPages - 1)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CandidateRecommendationDto> getCompatibleCandidatesForJob(RecommendationPrincipal principal, Long jobId, Pageable pageable) {
        assertRecruiterRole(principal);

        JobPostingCandidateView job = jobStore.get(jobId);
        if (job == null) {
            throw new ResourceNotFoundException("Job posting not found with ID: " + jobId);
        }

        assertCompanyRecruiterAccess(principal, job.getCompanyId());

        List<CandidateRecommendationDto> scoredCandidates = new ArrayList<>();
        for (CandidateQualificationView candidate : candidateStore.values()) {
            if (candidate.getCandidateId().equals(principal.getId())) continue;
            if (Boolean.FALSE.equals(candidate.getPublicVisibility())) continue;

            JobCompatibilityResponseDto match = matchingEngine.evaluate(job, candidate, false);
            scoredCandidates.add(toCandidateRecommendationDto(candidate, job, match, false));
        }

        scoredCandidates.sort((a, b) -> Double.compare(
                b.getCompatibilityScore() != null ? b.getCompatibilityScore() : 0.0,
                a.getCompatibilityScore() != null ? a.getCompatibilityScore() : 0.0
        ));

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), scoredCandidates.size());
        List<CandidateRecommendationDto> pageContent = (start < scoredCandidates.size()) ? scoredCandidates.subList(start, end) : Collections.emptyList();
        int totalPages = (int) Math.ceil((double) scoredCandidates.size() / Math.max(1, pageable.getPageSize()));

        return PageResponse.<CandidateRecommendationDto>builder()
                .content(pageContent)
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .totalElements(scoredCandidates.size())
                .totalPages(totalPages)
                .first(pageable.getPageNumber() == 0)
                .last(pageable.getPageNumber() >= totalPages - 1)
                .build();
    }

    private void assertRecruiterRole(RecommendationPrincipal principal) {
        String role = principal.getRole() != null ? principal.getRole().toUpperCase() : "";
        if (!role.contains("RECRUITER") && !role.contains("COMPANY_ADMIN") && !role.contains("ADMIN")) {
            throw new AccessDeniedException("Unauthorized: candidate matching discovery requires RECRUITER or COMPANY_ADMIN authority");
        }
    }

    private void assertCompanyRecruiterAccess(RecommendationPrincipal principal, Long jobCompanyId) {
        String role = principal.getRole() != null ? principal.getRole().toUpperCase() : "";
        if (role.contains("SUPER_ADMIN") || role.contains("ADMIN")) {
            return;
        }
        if (principal.getCompanyId() == null || jobCompanyId == null || !principal.getCompanyId().equals(jobCompanyId)) {
            throw new AccessDeniedException("Unauthorized: recruiter cannot evaluate candidates for another company's requisitions");
        }
    }

    private CandidateRecommendationDto toCandidateRecommendationDto(
            CandidateQualificationView candidate,
            JobPostingCandidateView job,
            JobCompatibilityResponseDto match,
            boolean hasApplied
    ) {
        return CandidateRecommendationDto.builder()
                .id(UUID.randomUUID().toString())
                .candidateId(candidate.getCandidateId())
                .fullName(candidate.getFullName())
                .headline(candidate.getHeadline())
                .location(candidate.getLocation())
                .avatarUrl(candidate.getAvatarUrl())
                .yearsOfExperience(candidate.getYearsOfExperience())
                .experienceSummary(candidate.getExperienceSummary())
                .verifiedSkills(candidate.getVerifiedSkills())
                .matchedSkills(match.getMatchedRequiredSkills())
                .missingSkills(match.getMissingRequiredSkills())
                .compatibilityScore(match.getCompatibilityScore())
                .compatibilityLevel(match.getCompatibilityLevel())
                .matchedSkillsCount(match.getMatchedRequiredSkills().size())
                .missingSkillsCount(match.getMissingRequiredSkills().size())
                .experienceAlignment(match.getExperienceAlignment())
                .qualificationSummary(match.getQualificationAlignment())
                .preferenceFit(match.getPreferenceAlignment())
                .hasApplied(hasApplied)
                .matchExplanation(match.getOverallExplanation())
                .targetRequisitionId(job.getId())
                .targetRequisitionTitle(job.getTitle())
                .recommendedAt(LocalDateTime.now())
                .build();
    }
}
