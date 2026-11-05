package com.hyrrapp.search.eligibility;

import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.skillmatching.RecruitmentSkillMatchingService;
import com.hyrrapp.search.skillmatching.SkillMatchRequest;
import com.hyrrapp.search.skillmatching.SkillMatchResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Production implementation of {@link CandidateEligibilityService} (Module 67).
 * <p>
 * Strictly enforces tenant boundaries, coordinates repository projection access,
 * and integrates with Module 66 for unified recruitment screening.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultCandidateEligibilityService implements CandidateEligibilityService {

    private final CandidateEligibilityEngine eligibilityEngine;
    private final JobSearchProjectionRepository jobRepository;
    private final CandidateSearchProjectionRepository candidateRepository;
    private final RecruitmentSkillMatchingService skillMatchingService;

    private static final int MAX_BATCH_LIMIT = 50;

    @Override
    public CandidateEligibilityResponseDto evaluateCandidateEligibility(
            CandidateEligibilityRequest request,
            SearchPrincipal principal
    ) {
        if (request == null) {
            throw new IllegalArgumentException("Eligibility request must not be null");
        }

        String jobTitle = "Job Requisition";
        String candidateName = "Candidate Profile";
        Double candidateExp = request.getCandidateExperienceYears();
        JobEligibilityRequirementDto reqs = request.getJobRequirements();

        // 1. Resolve Job Information
        if (request.getJobId() != null) {
            JobSearchProjection job = jobRepository.findById(request.getJobId())
                    .orElseThrow(() -> new IllegalArgumentException("Job requisition not found with id: " + request.getJobId()));

            authorizeJobAccess(job, principal);
            jobTitle = job.getTitle() + " at " + job.getCompanyName();

            if (reqs == null) {
                reqs = deriveDefaultRequirementsFromJob(job);
            }
        }

        // 2. Resolve Candidate Information
        if (request.getCandidateId() != null) {
            CandidateSearchProjection candidate = candidateRepository.findById(request.getCandidateId())
                    .or(() -> candidateRepository.findByUserId(request.getCandidateId()))
                    .orElseThrow(() -> new IllegalArgumentException("Candidate not found with id: " + request.getCandidateId()));

            authorizeCandidateAccess(candidate, principal);
            candidateName = candidate.getFullName();
            if (candidateExp == null && candidate.getExperienceYears() != null) {
                candidateExp = (double) candidate.getExperienceYears();
            }
        } else if (request.getCandidateName() != null) {
            candidateName = request.getCandidateName();
        }

        return eligibilityEngine.evaluateEligibility(
                request.getCandidateId(),
                request.getJobId(),
                candidateName,
                jobTitle,
                candidateExp,
                request.getEmploymentHistory(),
                request.getEducations(),
                request.getCertifications(),
                request.getCandidateLocation(),
                request.getCandidateWorkModes(),
                request.getCandidateEmploymentTypes(),
                reqs,
                LocalDate.now()
        );
    }

    @Override
    public BatchCandidateEligibilityResponseDto evaluateBatchEligibility(
            BatchCandidateEligibilityRequest request,
            SearchPrincipal principal
    ) {
        if (request == null || request.getJobId() == null) {
            throw new IllegalArgumentException("JobId is required for batch eligibility matching.");
        }

        JobSearchProjection job = jobRepository.findById(request.getJobId())
                .orElseThrow(() -> new IllegalArgumentException("Job requisition not found with id: " + request.getJobId()));

        authorizeJobAccess(job, principal);

        List<Long> candIds = request.getCandidateIds() != null ? request.getCandidateIds() : Collections.emptyList();
        if (candIds.size() > MAX_BATCH_LIMIT) {
            throw new IllegalArgumentException("Batch size exceeds maximum permitted limit of " + MAX_BATCH_LIMIT);
        }

        JobEligibilityRequirementDto reqs = request.getJobRequirements() != null
                ? request.getJobRequirements()
                : deriveDefaultRequirementsFromJob(job);

        List<CandidateEligibilityResponseDto> results = new ArrayList<>();
        int eligible = 0;
        int potentiallyEligible = 0;
        int ineligible = 0;
        int insufficient = 0;

        for (Long cId : candIds) {
            try {
                CandidateEligibilityRequest singleReq = CandidateEligibilityRequest.builder()
                        .candidateId(cId)
                        .jobId(request.getJobId())
                        .jobRequirements(reqs)
                        .build();

                CandidateEligibilityResponseDto res = evaluateCandidateEligibility(singleReq, principal);
                results.add(res);

                switch (res.getOverallStatus()) {
                    case ELIGIBLE -> eligible++;
                    case POTENTIALLY_ELIGIBLE -> potentiallyEligible++;
                    case INELIGIBLE -> ineligible++;
                    case INSUFFICIENT_INFORMATION -> insufficient++;
                    case NOT_EVALUATED -> {}
                }
            } catch (Exception e) {
                log.warn("Failed to evaluate candidate {} in batch eligibility: {}", cId, e.getMessage());
            }
        }

        // Rank results: ELIGIBLE first, then POTENTIALLY_ELIGIBLE, INSUFFICIENT_INFORMATION, INELIGIBLE
        results.sort(Comparator.comparingInt(r -> statusRank(r.getOverallStatus())));

        return BatchCandidateEligibilityResponseDto.builder()
                .jobId(request.getJobId())
                .jobTitle(job.getTitle() + " at " + job.getCompanyName())
                .totalEvaluated(results.size())
                .eligibleCount(eligible)
                .potentiallyEligibleCount(potentiallyEligible)
                .ineligibleCount(ineligible)
                .insufficientInfoCount(insufficient)
                .results(results)
                .build();
    }

    @Override
    public CombinedCandidateEvaluationResponseDto evaluateCombined(
            CandidateEligibilityRequest request,
            SearchPrincipal principal
    ) {
        // 1. Evaluate Module 67 Eligibility
        CandidateEligibilityResponseDto eligibilityResult = evaluateCandidateEligibility(request, principal);

        // 2. Evaluate Module 66 Skill Matching
        SkillMatchRequest skillReq = SkillMatchRequest.builder()
                .candidateId(request.getCandidateId())
                .jobId(request.getJobId())
                .candidateExperienceYears(request.getCandidateExperienceYears() != null
                        ? request.getCandidateExperienceYears().intValue() : null)
                .build();

        SkillMatchResponseDto skillResult = skillMatchingService.evaluateMatch(skillReq, principal);

        return CombinedCandidateEvaluationResponseDto.builder()
                .candidateId(request.getCandidateId())
                .jobId(request.getJobId())
                .candidateName(eligibilityResult.getCandidateName())
                .jobTitle(eligibilityResult.getJobTitle())
                .skillMatch(skillResult)
                .eligibilityMatch(eligibilityResult)
                .evaluationTimestamp(LocalDateTime.now())
                .build();
    }

    private JobEligibilityRequirementDto deriveDefaultRequirementsFromJob(JobSearchProjection job) {
        double minExp = 0.0;
        if (job.getExperienceLevel() != null) {
            String lvl = job.getExperienceLevel().toUpperCase(Locale.ROOT);
            if (lvl.contains("MID")) minExp = 3.0;
            else if (lvl.contains("SENIOR")) minExp = 5.0;
            else if (lvl.contains("LEAD")) minExp = 8.0;
            else if (lvl.contains("EXECUTIVE")) minExp = 10.0;
        }

        List<String> workModes = (job.getWorkMode() != null && !job.getWorkMode().isBlank())
                ? List.of(job.getWorkMode()) : Collections.emptyList();
        List<String> empTypes = (job.getEmploymentType() != null && !job.getEmploymentType().isBlank())
                ? List.of(job.getEmploymentType()) : Collections.emptyList();

        return JobEligibilityRequirementDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyId(job.getCompanyId())
                .minTotalExperienceYears(minExp)
                .relevantExperienceDomain(job.getTitle())
                .minRelevantExperienceYears(minExp > 1.0 ? minExp - 1.0 : 0.0)
                .requiredQualificationLevel(QualificationLevel.BACHELORS)
                .permittedWorkModes(workModes)
                .permittedEmploymentTypes(empTypes)
                .build();
    }

    private int statusRank(EligibilityStatus status) {
        if (status == null) return 5;
        return switch (status) {
            case ELIGIBLE -> 1;
            case POTENTIALLY_ELIGIBLE -> 2;
            case INSUFFICIENT_INFORMATION -> 3;
            case INELIGIBLE -> 4;
            case NOT_EVALUATED -> 5;
        };
    }

    private void authorizeJobAccess(JobSearchProjection job, SearchPrincipal principal) {
        if (principal == null) return;
        String role = principal.getRole() != null ? principal.getRole().toUpperCase(Locale.ROOT) : "";

        if (role.contains("ADMIN") || role.contains("SUPER_ADMIN")) {
            return;
        }

        if (role.contains("RECRUITER") && principal.getCompanyId() != null) {
            if (job.getCompanyId() != null && !job.getCompanyId().equals(principal.getCompanyId())) {
                if (!"ACTIVE".equalsIgnoreCase(job.getStatus())) {
                    throw new SecurityException("Access denied: Job requisition belongs to another organization.");
                }
            }
        }
    }

    private void authorizeCandidateAccess(CandidateSearchProjection candidate, SearchPrincipal principal) {
        if (Boolean.TRUE.equals(candidate.getPublicProfile())) {
            return;
        }

        if (principal == null) {
            throw new SecurityException("Authentication required to access private candidate profile.");
        }

        String role = principal.getRole() != null ? principal.getRole().toUpperCase(Locale.ROOT) : "";
        if (role.contains("ADMIN") || role.contains("RECRUITER")) {
            return;
        }

        if (principal.getId() != null && principal.getId().equals(candidate.getUserId())) {
            return;
        }

        throw new SecurityException("Access denied: Private candidate profile requires recruiter or admin privileges.");
    }
}
