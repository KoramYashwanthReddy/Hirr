package com.hyrrapp.search.matchexplanation;

import com.hyrrapp.search.eligibility.*;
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

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Production implementation of {@link MatchExplanationService} (Module 68).
 * <p>
 * Aggregates evidence from Module 66 (Skill Matching) and Module 67 (Candidate Eligibility),
 * executes deterministic explainable scoring, enforces tenant isolation, and provides
 * requirement-level transparency.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultMatchExplanationService implements MatchExplanationService {

    private final MatchExplanationScoringEngine scoringEngine;
    private final JobSearchProjectionRepository jobRepository;
    private final CandidateSearchProjectionRepository candidateRepository;
    private final RecruitmentSkillMatchingService skillMatchingService;
    private final CandidateEligibilityService eligibilityService;

    private static final int MAX_BATCH_LIMIT = 50;
    private static final int MAX_COMPARE_LIMIT = 5;

    private final AtomicReference<MatchScoringConfigDto> activeConfig =
            new AtomicReference<>(MatchScoringConfigDto.builder().build());

    @Override
    public CandidateMatchExplanationResponseDto evaluateMatchExplanation(
            CandidateMatchExplanationRequest request,
            SearchPrincipal principal
    ) {
        if (request == null) {
            throw new IllegalArgumentException("Match explanation request must not be null");
        }

        String jobTitle = "Job Requisition";
        String candidateName = "Candidate Profile";
        Double candidateExp = request.getCandidateExperienceYears();

        // 1. Resolve & Authorize Job
        if (request.getJobId() != null) {
            JobSearchProjection job = jobRepository.findById(request.getJobId())
                    .orElseThrow(() -> new IllegalArgumentException("Job requisition not found with id: " + request.getJobId()));
            authorizeJobAccess(job, principal);
            jobTitle = job.getTitle() + " at " + job.getCompanyName();
        }

        // 2. Resolve & Authorize Candidate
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

        // 3. Delegate to Module 66 for Skill Matching
        SkillMatchRequest skillReq = SkillMatchRequest.builder()
                .candidateId(request.getCandidateId())
                .jobId(request.getJobId())
                .candidateExperienceYears(candidateExp != null ? candidateExp.intValue() : null)
                .build();
        SkillMatchResponseDto skillResult = skillMatchingService.evaluateMatch(skillReq, principal);

        // 4. Delegate to Module 67 for Eligibility Evaluation
        CandidateEligibilityRequest elReq = CandidateEligibilityRequest.builder()
                .candidateId(request.getCandidateId())
                .jobId(request.getJobId())
                .candidateName(candidateName)
                .candidateExperienceYears(candidateExp)
                .candidateLocation(request.getCandidateLocation())
                .candidateWorkModes(request.getCandidateWorkModes())
                .candidateEmploymentTypes(request.getCandidateEmploymentTypes())
                .jobRequirements(request.getInlineRequirements())
                .build();
        CandidateEligibilityResponseDto eligibilityResult = eligibilityService.evaluateCandidateEligibility(elReq, principal);

        // 5. Aggregate Evidence and Calculate Explainable Score via Pure Engine
        return scoringEngine.buildMatchExplanation(
                request.getCandidateId(),
                request.getJobId(),
                candidateName,
                jobTitle,
                skillResult,
                eligibilityResult,
                activeConfig.get()
        );
    }

    @Override
    public BatchMatchExplanationResponseDto evaluateBatchMatchExplanation(
            BatchMatchExplanationRequest request,
            SearchPrincipal principal
    ) {
        if (request == null || request.getJobId() == null) {
            throw new IllegalArgumentException("JobId is required for batch match explanation.");
        }

        JobSearchProjection job = jobRepository.findById(request.getJobId())
                .orElseThrow(() -> new IllegalArgumentException("Job requisition not found with id: " + request.getJobId()));
        authorizeJobAccess(job, principal);

        List<Long> candIds = request.getCandidateIds() != null ? request.getCandidateIds() : Collections.emptyList();
        if (candIds.size() > MAX_BATCH_LIMIT) {
            throw new IllegalArgumentException("Batch size exceeds maximum permitted limit of " + MAX_BATCH_LIMIT);
        }

        List<CandidateMatchExplanationResponseDto> evaluations = new ArrayList<>();
        int eligibleCount = 0;
        int ineligibleCount = 0;
        double scoreSum = 0.0;

        for (Long cId : candIds) {
            try {
                CandidateMatchExplanationRequest singleReq = CandidateMatchExplanationRequest.builder()
                        .candidateId(cId)
                        .jobId(request.getJobId())
                        .build();

                CandidateMatchExplanationResponseDto eval = evaluateMatchExplanation(singleReq, principal);

                if (Boolean.TRUE.equals(request.getExcludeIneligible()) && !eval.isEligible()) {
                    continue; // Skip ineligible candidates if requested
                }

                evaluations.add(eval);
                if (eval.isEligible()) eligibleCount++;
                else ineligibleCount++;
                scoreSum += eval.getOverallMatchScore();
            } catch (Exception e) {
                log.warn("Failed to evaluate candidate {} in batch explanation: {}", cId, e.getMessage());
            }
        }

        // Rank candidates: First by eligibility tier, then by overallMatchScore descending
        evaluations.sort((a, b) -> {
            int rankA = statusRank(a.getEligibilityStatus());
            int rankB = statusRank(b.getEligibilityStatus());
            if (rankA != rankB) {
                return Integer.compare(rankA, rankB);
            }
            return Double.compare(b.getOverallMatchScore(), a.getOverallMatchScore());
        });

        double avgScore = evaluations.isEmpty() ? 0.0 : Math.round((scoreSum / evaluations.size()) * 10.0) / 10.0;

        return BatchMatchExplanationResponseDto.builder()
                .jobId(request.getJobId())
                .jobTitle(job.getTitle() + " at " + job.getCompanyName())
                .totalEvaluated(evaluations.size())
                .eligibleCount(eligibleCount)
                .ineligibleCount(ineligibleCount)
                .averageMatchScore(avgScore)
                .evaluations(evaluations)
                .build();
    }

    @Override
    public CandidateComparisonResponseDto compareCandidates(
            CandidateComparisonRequest request,
            SearchPrincipal principal
    ) {
        if (request == null || request.getJobId() == null) {
            throw new IllegalArgumentException("JobId is required for candidate comparison.");
        }

        List<Long> candIds = request.getCandidateIds() != null ? request.getCandidateIds() : Collections.emptyList();
        if (candIds.size() < 2 || candIds.size() > MAX_COMPARE_LIMIT) {
            throw new IllegalArgumentException("Candidate comparison requires between 2 and " + MAX_COMPARE_LIMIT + " candidate IDs.");
        }

        JobSearchProjection job = jobRepository.findById(request.getJobId())
                .orElseThrow(() -> new IllegalArgumentException("Job requisition not found with id: " + request.getJobId()));
        authorizeJobAccess(job, principal);

        List<CandidateMatchExplanationResponseDto> evals = new ArrayList<>();
        for (Long cId : candIds) {
            CandidateMatchExplanationRequest req = CandidateMatchExplanationRequest.builder()
                    .candidateId(cId)
                    .jobId(request.getJobId())
                    .build();
            evals.add(evaluateMatchExplanation(req, principal));
        }

        // Build comparison matrix
        Map<String, Map<Long, String>> matrix = new LinkedHashMap<>();
        matrix.put("Overall Match Score", new LinkedHashMap<>());
        matrix.put("Match Quality Tier", new LinkedHashMap<>());
        matrix.put("Eligibility Status", new LinkedHashMap<>());
        matrix.put("Required Skills Coverage", new LinkedHashMap<>());
        matrix.put("Preferred Skills Coverage", new LinkedHashMap<>());
        matrix.put("Experience Evaluation", new LinkedHashMap<>());
        matrix.put("Education Qualification", new LinkedHashMap<>());
        matrix.put("Certifications Verified", new LinkedHashMap<>());

        for (CandidateMatchExplanationResponseDto eval : evals) {
            Long cId = eval.getCandidateId();
            matrix.get("Overall Match Score").put(cId, String.format(Locale.ROOT, "%.1f / 100", eval.getOverallMatchScore()));
            matrix.get("Match Quality Tier").put(cId, eval.getMatchQualityTier());
            matrix.get("Eligibility Status").put(cId, eval.getEligibilityStatus() != null ? eval.getEligibilityStatus().name() : "N/A");

            DimensionScoreDto reqSkill = eval.getDimensionScores().get(MatchScoringDimension.REQUIRED_SKILLS);
            matrix.get("Required Skills Coverage").put(cId, reqSkill != null ? String.format(Locale.ROOT, "%.1f%%", reqSkill.getRawScore()) : "N/A");

            DimensionScoreDto prefSkill = eval.getDimensionScores().get(MatchScoringDimension.PREFERRED_SKILLS);
            matrix.get("Preferred Skills Coverage").put(cId, prefSkill != null ? String.format(Locale.ROOT, "%.1f%%", prefSkill.getRawScore()) : "N/A");

            DimensionScoreDto exp = eval.getDimensionScores().get(MatchScoringDimension.RELEVANT_EXPERIENCE);
            matrix.get("Experience Evaluation").put(cId, exp != null ? exp.getStatusExplanation() : "N/A");

            DimensionScoreDto edu = eval.getDimensionScores().get(MatchScoringDimension.EDUCATION);
            matrix.get("Education Qualification").put(cId, edu != null ? edu.getStatusExplanation() : "N/A");

            DimensionScoreDto cert = eval.getDimensionScores().get(MatchScoringDimension.CERTIFICATIONS);
            matrix.get("Certifications Verified").put(cId, cert != null ? cert.getStatusExplanation() : "N/A");
        }

        String summary = String.format(Locale.ROOT,
                "Compared %d candidates for '%s'. Highest match: %s (%.1f, %s).",
                evals.size(), job.getTitle(),
                evals.stream().max(Comparator.comparingDouble(CandidateMatchExplanationResponseDto::getOverallMatchScore))
                        .map(CandidateMatchExplanationResponseDto::getCandidateName).orElse("N/A"),
                evals.stream().mapToDouble(CandidateMatchExplanationResponseDto::getOverallMatchScore).max().orElse(0.0),
                evals.get(0).getMatchQualityTier());

        return CandidateComparisonResponseDto.builder()
                .jobId(request.getJobId())
                .jobTitle(job.getTitle() + " at " + job.getCompanyName())
                .candidates(evals)
                .comparisonMatrix(matrix)
                .comparisonSummary(summary)
                .build();
    }

    @Override
    public MatchScoringConfigDto getScoringConfig() {
        return activeConfig.get();
    }

    @Override
    public MatchScoringConfigDto updateScoringConfig(
            MatchScoringConfigDto updatedConfig,
            SearchPrincipal principal
    ) {
        if (principal == null || principal.getRole() == null ||
                (!principal.getRole().toUpperCase(Locale.ROOT).contains("ADMIN") &&
                        !principal.getRole().toUpperCase(Locale.ROOT).contains("SUPER_ADMIN"))) {
            throw new SecurityException("Unauthorized: Only platform administrators can update match scoring configuration.");
        }

        if (updatedConfig == null || !updatedConfig.isValid()) {
            throw new IllegalArgumentException("Invalid scoring configuration: weights must be non-negative and sum to 1.0.");
        }

        activeConfig.set(updatedConfig);
        log.info("Match scoring configuration updated to version {} by principal {}",
                updatedConfig.getVersion(), principal.getUsername());
        return activeConfig.get();
    }

    // =========================================================================
    // Tenant & Access Authorization Helpers
    // =========================================================================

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
}

