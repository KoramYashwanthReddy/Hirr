package com.hyrrapp.search.crossprofile;

import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.skillmatching.JobSkillRequirementInputDto;
import com.hyrrapp.search.skillmatching.SkillRequirementType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Production implementation of {@link CrossProfileMatchingService} (Module 69).
 * <p>
 * Orchestrates multi-candidate retrieval, enforces multi-tenant boundary checks,
 * parses recorded profile skills, and delegates pure comparisons to {@link CrossProfileMatchingEngine}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultCrossProfileMatchingService implements CrossProfileMatchingService {

    private final CrossProfileMatchingEngine matchingEngine;
    private final CompetencyTaxonomyRegistry competencyRegistry;
    private final CandidateSearchProjectionRepository candidateRepository;
    private final JobSearchProjectionRepository jobRepository;

    private static final int MIN_COHORT_LIMIT = 2;
    private static final int MAX_COHORT_LIMIT = 10;
    private static final Pattern DELIMITER_PATTERN = Pattern.compile("[,;|\\n]+");

    @Override
    public CrossProfileComparisonResponseDto compareProfiles(
            CrossProfileComparisonRequest request,
            SearchPrincipal principal
    ) {
        if (request == null) {
            throw new IllegalArgumentException("Cross-profile comparison request must not be null.");
        }

        List<ProfileSkillSummaryDto> candidateSummaries = new ArrayList<>();

        // 1. If inline candidates are provided (for testing or direct evaluation), use them
        if (request.getInlineCandidateProfiles() != null && !request.getInlineCandidateProfiles().isEmpty()) {
            candidateSummaries.addAll(request.getInlineCandidateProfiles());
        } else {
            // 2. Resolve candidates by ID from persistent storage
            List<Long> candIds = request.getCandidateIds() != null ? request.getCandidateIds() : Collections.emptyList();
            if (candIds.size() < MIN_COHORT_LIMIT || candIds.size() > MAX_COHORT_LIMIT) {
                throw new IllegalArgumentException(String.format(
                        "Cross-profile comparison requires between %d and %d candidates (provided: %d).",
                        MIN_COHORT_LIMIT, MAX_COHORT_LIMIT, candIds.size()
                ));
            }

            for (Long cId : candIds) {
                CandidateSearchProjection proj = candidateRepository.findById(cId)
                        .or(() -> candidateRepository.findByUserId(cId))
                        .orElseThrow(() -> new IllegalArgumentException("Candidate not found with id: " + cId));

                authorizeCandidateAccess(proj, principal);

                List<String> parsedSkills = parseSkills(proj.getSkills());
                candidateSummaries.add(ProfileSkillSummaryDto.builder()
                        .candidateId(proj.getId() != null ? proj.getId() : proj.getUserId())
                        .candidateName(proj.getFullName())
                        .headline(proj.getHeadline())
                        .experienceYears(proj.getExperienceYears() != null ? proj.getExperienceYears().doubleValue() : 0.0)
                        .currentCompany(proj.getCurrentCompany())
                        .rawSkills(parsedSkills)
                        .build());
            }
        }

        if (candidateSummaries.size() < MIN_COHORT_LIMIT) {
            throw new IllegalArgumentException("At least " + MIN_COHORT_LIMIT + " candidates are required for comparison.");
        }

        return matchingEngine.compareProfiles(candidateSummaries, request.getTargetCompetencyIds());
    }

    @Override
    public CandidateJobComparisonResponseDto compareAgainstJob(
            CandidateJobComparisonRequest request,
            SearchPrincipal principal
    ) {
        if (request == null || request.getJobId() == null) {
            throw new IllegalArgumentException("JobId is required for job requirement comparison.");
        }

        JobSearchProjection job = jobRepository.findById(request.getJobId())
                .orElseThrow(() -> new IllegalArgumentException("Job requisition not found with id: " + request.getJobId()));

        authorizeJobAccess(job, principal);

        List<ProfileSkillSummaryDto> candidates = new ArrayList<>();
        if (request.getInlineCandidates() != null && !request.getInlineCandidates().isEmpty()) {
            candidates.addAll(request.getInlineCandidates());
        } else {
            List<Long> candIds = request.getCandidateIds() != null ? request.getCandidateIds() : Collections.emptyList();
            if (candIds.size() < MIN_COHORT_LIMIT || candIds.size() > MAX_COHORT_LIMIT) {
                throw new IllegalArgumentException(String.format(
                        "Job comparison requires between %d and %d candidates (provided: %d).",
                        MIN_COHORT_LIMIT, MAX_COHORT_LIMIT, candIds.size()
                ));
            }

            for (Long cId : candIds) {
                CandidateSearchProjection proj = candidateRepository.findById(cId)
                        .or(() -> candidateRepository.findByUserId(cId))
                        .orElseThrow(() -> new IllegalArgumentException("Candidate not found with id: " + cId));

                authorizeCandidateAccess(proj, principal);

                candidates.add(ProfileSkillSummaryDto.builder()
                        .candidateId(proj.getId() != null ? proj.getId() : proj.getUserId())
                        .candidateName(proj.getFullName())
                        .headline(proj.getHeadline())
                        .experienceYears(proj.getExperienceYears() != null ? proj.getExperienceYears().doubleValue() : 0.0)
                        .currentCompany(proj.getCurrentCompany())
                        .rawSkills(parseSkills(proj.getSkills()))
                        .build());
            }
        }

        List<JobSkillRequirementInputDto> jobReqs = parseJobRequirements(job.getSkills());

        return matchingEngine.compareAgainstJob(
                job.getId(),
                job.getTitle(),
                job.getCompanyName(),
                jobReqs,
                candidates
        );
    }

    @Override
    public List<CompetencyDefinitionDto> getCompetencyFramework() {
        return competencyRegistry.getAllCompetencies();
    }

    private List<String> parseSkills(String skillsStr) {
        if (skillsStr == null || skillsStr.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(DELIMITER_PATTERN.split(skillsStr))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
    }

    private List<JobSkillRequirementInputDto> parseJobRequirements(String skillsStr) {
        if (skillsStr == null || skillsStr.isBlank()) {
            return Collections.emptyList();
        }
        List<String> tokens = Arrays.stream(DELIMITER_PATTERN.split(skillsStr))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();

        List<JobSkillRequirementInputDto> reqs = new ArrayList<>();
        // Convention: First 65% are required, remaining are preferred
        int splitIndex = (int) Math.ceil(tokens.size() * 0.65);
        for (int i = 0; i < tokens.size(); i++) {
            SkillRequirementType type = (i < splitIndex)
                    ? SkillRequirementType.REQUIRED
                    : SkillRequirementType.PREFERRED;
            reqs.add(JobSkillRequirementInputDto.builder()
                    .skillName(tokens.get(i))
                    .requirementType(type)
                    .build());
        }
        return reqs;
    }

    private void authorizeJobAccess(JobSearchProjection job, SearchPrincipal principal) {
        if (principal == null || job == null) return;
        if ("ADMIN".equalsIgnoreCase(principal.getRole())) return;

        if (job.getCompanyId() != null && principal.getCompanyId() != null
                && !job.getCompanyId().equals(principal.getCompanyId())) {
            throw new SecurityException("Tenant access denied: Job belongs to a different organization");
        }
    }

    private void authorizeCandidateAccess(CandidateSearchProjection candidate, SearchPrincipal principal) {
        if (principal == null || candidate == null) return;
        if ("ADMIN".equalsIgnoreCase(principal.getRole())) return;

        // If candidate is private and does not belong to the user/tenant
        if (Boolean.FALSE.equals(candidate.getPublicProfile()) &&
                !candidate.getUserId().equals(principal.getId())) {
            throw new SecurityException("Access denied: Candidate profile is private.");
        }
    }
}

