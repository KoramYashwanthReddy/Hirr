package com.hyrrapp.search.comparison;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.eligibility.CandidateEligibilityRequest;
import com.hyrrapp.search.eligibility.CandidateEligibilityResponseDto;
import com.hyrrapp.search.eligibility.CandidateEligibilityService;
import com.hyrrapp.search.matchexplanation.CandidateMatchExplanationRequest;
import com.hyrrapp.search.matchexplanation.CandidateMatchExplanationResponseDto;
import com.hyrrapp.search.matchexplanation.MatchExplanationService;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.SavedCandidateComparison;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.SavedCandidateComparisonRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.skillmatching.RecruitmentSkillMatchingService;
import com.hyrrapp.search.skillmatching.SkillMatchRequest;
import com.hyrrapp.search.skillmatching.SkillMatchResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Production implementation of {@link CandidateComparisonService} (Module 70).
 * <p>
 * Orchestrates multi-candidate evaluations across Modules 66, 67, 68, and 69,
 * manages saved comparison snapshots, enforces multi-tenant boundaries, and
 * generates structured CSV export reports.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultCandidateComparisonService implements CandidateComparisonService {

    private final CandidateComparisonEvaluationEngine evaluationEngine;
    private final JobSearchProjectionRepository jobRepository;
    private final CandidateSearchProjectionRepository candidateRepository;
    private final SavedCandidateComparisonRepository savedComparisonRepository;
    private final RecruitmentSkillMatchingService skillMatchingService;
    private final CandidateEligibilityService eligibilityService;
    private final MatchExplanationService matchExplanationService;
    private final ObjectMapper objectMapper;

    private static final int MIN_COHORT_LIMIT = 2;
    private static final int MAX_COHORT_LIMIT = 10;

    @Override
    @Transactional(readOnly = true)
    public CandidateComparisonEvaluationResponseDto evaluateComparison(
            CandidateComparisonEvaluationRequest request,
            SearchPrincipal principal
    ) {
        if (request == null || request.getJobId() == null) {
            throw new IllegalArgumentException("JobId is required for candidate comparison evaluation.");
        }

        List<Long> candIds = request.getCandidateIds() != null ? request.getCandidateIds().stream().distinct().toList() : Collections.emptyList();
        if (candIds.size() < MIN_COHORT_LIMIT || candIds.size() > MAX_COHORT_LIMIT) {
            throw new IllegalArgumentException(String.format(
                    "Candidate comparison evaluation requires between %d and %d unique candidates (provided: %d).",
                    MIN_COHORT_LIMIT, MAX_COHORT_LIMIT, candIds.size()
            ));
        }

        // 1. Resolve & Authorize Job
        JobSearchProjection job = jobRepository.findById(request.getJobId())
                .orElseThrow(() -> new IllegalArgumentException("Job requisition not found with id: " + request.getJobId()));
        authorizeJobAccess(job, principal);

        // 2. Resolve & Authorize Candidates
        List<CandidateSearchProjection> candidates = new ArrayList<>();
        for (Long cId : candIds) {
            CandidateSearchProjection cand = candidateRepository.findById(cId)
                    .or(() -> candidateRepository.findByUserId(cId))
                    .orElseThrow(() -> new IllegalArgumentException("Candidate not found with id: " + cId));
            authorizeCandidateAccess(cand, principal);
            candidates.add(cand);
        }

        // 3. Delegate to Modules 66, 67, and 68 for each candidate
        Map<Long, SkillMatchResponseDto> skillResults = new HashMap<>();
        Map<Long, CandidateEligibilityResponseDto> eligibilityResults = new HashMap<>();
        Map<Long, CandidateMatchExplanationResponseDto> matchExplResults = new HashMap<>();

        for (CandidateSearchProjection cand : candidates) {
            Long cId = cand.getId() != null ? cand.getId() : cand.getUserId();

            // Module 66: Skill Match
            SkillMatchRequest skillReq = SkillMatchRequest.builder()
                    .candidateId(cId)
                    .jobId(job.getId())
                    .candidateExperienceYears(cand.getExperienceYears())
                    .build();
            SkillMatchResponseDto skillDto = skillMatchingService.evaluateMatch(skillReq, principal);
            skillResults.put(cId, skillDto);

            // Module 67: Eligibility
            CandidateEligibilityRequest elReq = CandidateEligibilityRequest.builder()
                    .candidateId(cId)
                    .jobId(job.getId())
                    .candidateName(cand.getFullName())
                    .candidateExperienceYears(cand.getExperienceYears() != null ? cand.getExperienceYears().doubleValue() : 0.0)
                    .candidateLocation(cand.getLocation())
                    .build();
            CandidateEligibilityResponseDto elDto = eligibilityService.evaluateCandidateEligibility(elReq, principal);
            eligibilityResults.put(cId, elDto);

            // Module 68: Match Explanation & Scoring
            CandidateMatchExplanationRequest explReq = CandidateMatchExplanationRequest.builder()
                    .candidateId(cId)
                    .jobId(job.getId())
                    .build();
            CandidateMatchExplanationResponseDto explDto = matchExplanationService.evaluateMatchExplanation(explReq, principal);
            matchExplResults.put(cId, explDto);
        }

        // 4. Pure Calculation Engine execution
        return evaluationEngine.evaluateComparison(
                job,
                candidates,
                skillResults,
                eligibilityResults,
                matchExplResults,
                request.getComparisonName()
        );
    }

    @Override
    @Transactional
    public SavedCandidateComparisonDto saveComparison(
            SaveCandidateComparisonRequest request,
            SearchPrincipal principal
    ) {
        if (request == null || request.getJobId() == null) {
            throw new IllegalArgumentException("JobId is required to save a candidate comparison.");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("Comparison name must not be blank.");
        }

        List<Long> candIds = request.getCandidateIds() != null ? request.getCandidateIds().stream().distinct().toList() : Collections.emptyList();
        if (candIds.size() < MIN_COHORT_LIMIT || candIds.size() > MAX_COHORT_LIMIT) {
            throw new IllegalArgumentException(String.format(
                    "Saving a comparison requires between %d and %d candidates (provided: %d).",
                    MIN_COHORT_LIMIT, MAX_COHORT_LIMIT, candIds.size()
            ));
        }

        Long tenantId = principal != null && principal.getCompanyId() != null ? principal.getCompanyId() : 1L;
        Long userId = principal != null && principal.getId() != null ? principal.getId() : 1L;

        // Verify Job exists and matches tenant
        JobSearchProjection job = jobRepository.findById(request.getJobId())
                .orElseThrow(() -> new IllegalArgumentException("Job requisition not found with id: " + request.getJobId()));
        authorizeJobAccess(job, principal);

        // Verify candidates exist and match tenant
        for (Long cId : candIds) {
            CandidateSearchProjection cand = candidateRepository.findById(cId)
                    .or(() -> candidateRepository.findByUserId(cId))
                    .orElseThrow(() -> new IllegalArgumentException("Candidate not found with id: " + cId));
            authorizeCandidateAccess(cand, principal);
        }

        String candIdsJson;
        try {
            candIdsJson = objectMapper.writeValueAsString(candIds);
        } catch (Exception e) {
            candIdsJson = candIds.toString();
        }

        String comparisonId = "cmp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        LocalDateTime now = LocalDateTime.now();

        SavedCandidateComparison entity = SavedCandidateComparison.builder()
                .comparisonId(comparisonId)
                .name(request.getName().trim())
                .description(request.getDescription())
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .candidateIdsJson(candIdsJson)
                .candidateCount(candIds.size())
                .tenantId(tenantId)
                .ownerUserId(userId)
                .evaluationSummaryJson(request.getNotes())
                .createdAt(now)
                .updatedAt(now)
                .lastViewedAt(now)
                .build();

        SavedCandidateComparison saved = savedComparisonRepository.save(entity);

        return mapToDto(saved, candIds);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SavedCandidateComparisonDto> getSavedComparisons(SearchPrincipal principal) {
        Long tenantId = principal != null && principal.getCompanyId() != null ? principal.getCompanyId() : 1L;
        List<SavedCandidateComparison> list = savedComparisonRepository.findByTenantIdOrderByUpdatedAtDesc(tenantId);

        return list.stream().map(this::mapToDtoSafe).toList();
    }

    @Override
    @Transactional
    public SavedCandidateComparisonDto getSavedComparisonById(Long id, SearchPrincipal principal) {
        Long tenantId = principal != null && principal.getCompanyId() != null ? principal.getCompanyId() : 1L;
        SavedCandidateComparison entity = savedComparisonRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Saved comparison not found with id: " + id));

        entity.setLastViewedAt(LocalDateTime.now());
        savedComparisonRepository.save(entity);

        return mapToDtoSafe(entity);
    }

    @Override
    @Transactional
    public void deleteSavedComparison(Long id, SearchPrincipal principal) {
        Long tenantId = principal != null && principal.getCompanyId() != null ? principal.getCompanyId() : 1L;
        SavedCandidateComparison entity = savedComparisonRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Saved comparison not found with id: " + id));

        savedComparisonRepository.delete(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportComparisonCsv(
            CandidateComparisonEvaluationRequest request,
            SearchPrincipal principal
    ) {
        CandidateComparisonEvaluationResponseDto eval = evaluateComparison(request, principal);
        StringBuilder sb = new StringBuilder();

        // 1. Metadata Header
        sb.append("\"HirrApp HUSP — Candidate Comparison & Evaluation Report\"\n");
        sb.append("\"Comparison Name:\",\"").append(escapeCsv(eval.getComparisonName())).append("\"\n");
        sb.append("\"Job Title:\",\"").append(escapeCsv(eval.getJobTitle())).append("\"\n");
        sb.append("\"Job ID:\",\"").append(eval.getJobId()).append("\"\n");
        sb.append("\"Company:\",\"").append(escapeCsv(eval.getCompanyName())).append("\"\n");
        sb.append("\"Evaluated At:\",\"").append(eval.getEvaluatedAt()).append("\"\n");
        sb.append("\"Scoring Config Version:\",\"").append(eval.getScoringConfigVersion()).append("\"\n");
        sb.append("\"Candidate Count:\",\"").append(eval.getCandidateCount()).append("\"\n");
        sb.append("\n");

        // 2. Candidate Overview Header
        sb.append("\"Evaluation Dimension\",\"Criterion / Requirement\",\"Benchmark\"");
        for (CandidateEvaluationSummaryDto cand : eval.getCandidates()) {
            sb.append(",\"").append(escapeCsv(cand.getCandidateName())).append("\"");
        }
        sb.append("\n");

        // Candidate Headline Sub-row
        sb.append("\"Profile Details\",\"Headline\",\"-\"");
        for (CandidateEvaluationSummaryDto cand : eval.getCandidates()) {
            sb.append(",\"").append(escapeCsv(cand.getHeadline())).append("\"");
        }
        sb.append("\n");

        // Candidate Company Sub-row
        sb.append("\"Profile Details\",\"Current Company\",\"-\"");
        for (CandidateEvaluationSummaryDto cand : eval.getCandidates()) {
            sb.append(",\"").append(escapeCsv(cand.getCurrentCompany())).append("\"");
        }
        sb.append("\n");

        // 3. Matrix Rows
        for (ComparisonMatrixRowDto row : eval.getMatrixRows()) {
            sb.append("\"").append(escapeCsv(row.getDimension().getDisplayName())).append("\",");
            sb.append("\"").append(escapeCsv(row.getCriterionLabel())).append("\",");
            sb.append("\"").append(escapeCsv(row.getRequirementBenchmark() != null ? row.getRequirementBenchmark() : "-")).append("\"");

            for (CandidateEvaluationSummaryDto cand : eval.getCandidates()) {
                String val = row.getValuesPerCandidate().getOrDefault(cand.getCandidateId(), "N/A");
                sb.append(",\"").append(escapeCsv(val)).append("\"");
            }
            sb.append("\n");
        }
        sb.append("\n");

        // 4. Comparative Insights Section
        sb.append("\"Comparative Insights & Observations\"\n");
        sb.append("\"Insight Type\",\"Dimension\",\"Title\",\"Evidence\",\"Description\"\n");
        for (ComparativeInsightDto insight : eval.getInsights()) {
            sb.append("\"").append(escapeCsv(insight.getType().getLabel())).append("\",");
            sb.append("\"").append(escapeCsv(insight.getDimension().getDisplayName())).append("\",");
            sb.append("\"").append(escapeCsv(insight.getTitle())).append("\",");
            sb.append("\"").append(escapeCsv(insight.getEvidence())).append("\",");
            sb.append("\"").append(escapeCsv(insight.getDescription())).append("\"\n");
        }
        sb.append("\n");

        // 5. Disclaimer
        sb.append("\"Disclaimer:\",\"This factual comparison report was generated deterministically by HirrApp HUSP without AI, probabilistic scoring, or automated hiring decisions. Final recruitment decisions are exclusively reserved for authorized human personnel.\"\n");

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================

    private SavedCandidateComparisonDto mapToDtoSafe(SavedCandidateComparison entity) {
        List<Long> candIds = new ArrayList<>();
        try {
            candIds = objectMapper.readValue(entity.getCandidateIdsJson(), new TypeReference<List<Long>>() {});
        } catch (Exception e) {
            String raw = entity.getCandidateIdsJson().replaceAll("[\\[\\]\\s]", "");
            if (!raw.isBlank()) {
                for (String part : raw.split(",")) {
                    try {
                        candIds.add(Long.parseLong(part.trim()));
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return mapToDto(entity, candIds);
    }

    private SavedCandidateComparisonDto mapToDto(SavedCandidateComparison entity, List<Long> candIds) {
        return SavedCandidateComparisonDto.builder()
                .id(entity.getId())
                .comparisonId(entity.getComparisonId())
                .name(entity.getName())
                .description(entity.getDescription())
                .jobId(entity.getJobId())
                .jobTitle(entity.getJobTitle())
                .candidateIds(candIds)
                .candidateCount(entity.getCandidateCount())
                .ownerUserId(entity.getOwnerUserId())
                .tenantId(entity.getTenantId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .lastViewedAt(entity.getLastViewedAt())
                .build();
    }

    private String escapeCsv(String str) {
        if (str == null) return "";
        return str.replace("\"", "\"\"");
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
        if (role.contains("ADMIN") || role.contains("RECRUITER") || role.contains("HIRING_MANAGER")) {
            return;
        }

        if (principal.getId() != null && principal.getId().equals(candidate.getUserId())) {
            return;
        }

        throw new SecurityException("Access denied: Private candidate profile requires recruiter or admin privileges.");
    }
}

