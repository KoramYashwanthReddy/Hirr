package com.hyrrapp.search.skillmatching;

import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Production implementation of {@link RecruitmentSkillMatchingService} (Module 66).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultRecruitmentSkillMatchingService implements RecruitmentSkillMatchingService {

    private final SkillTaxonomyRegistry taxonomyRegistry;
    private final SkillMatchingEngine matchingEngine;
    private final JobSearchProjectionRepository jobRepository;
    private final CandidateSearchProjectionRepository candidateRepository;

    private static final Pattern DELIMITER_PATTERN = Pattern.compile("[,;|•\n]+");

    @Override
    public SkillMatchResponseDto evaluateMatch(SkillMatchRequest request, SearchPrincipal principal) {
        if (request == null) {
            throw new IllegalArgumentException("Skill match request must not be null");
        }

        List<JobSkillRequirementInputDto> jobReqs = new ArrayList<>();
        List<CandidateSkillInputDto> candSkills = new ArrayList<>();
        String jobTitle = "Job Requisition";
        String candidateName = "Candidate Profile";
        Integer candidateExp = request.getCandidateExperienceYears();
        Integer jobExp = request.getJobRequiredExperienceYears();

        // 1. Resolve Job Requirements
        if (request.getJobId() != null) {
            JobSearchProjection job = jobRepository.findById(request.getJobId())
                    .orElseThrow(() -> new IllegalArgumentException("Job posting not found with id: " + request.getJobId()));

            authorizeJobAccess(job, principal);
            jobTitle = job.getTitle() + " at " + job.getCompanyName();

            if (request.getJobSkills() != null && !request.getJobSkills().isEmpty()) {
                jobReqs.addAll(request.getJobSkills());
            } else if (job.getSkills() != null && !job.getSkills().isBlank()) {
                jobReqs.addAll(parseSkillsFromProjection(job.getSkills()));
            }
        } else if (request.getJobSkills() != null) {
            jobReqs.addAll(request.getJobSkills());
        }

        // 2. Resolve Candidate Skills
        if (request.getCandidateId() != null) {
            CandidateSearchProjection candidate = candidateRepository.findById(request.getCandidateId())
                    .or(() -> candidateRepository.findByUserId(request.getCandidateId()))
                    .orElseThrow(() -> new IllegalArgumentException("Candidate profile not found with id: " + request.getCandidateId()));

            authorizeCandidateAccess(candidate, principal);
            candidateName = candidate.getFullName();
            if (candidateExp == null) {
                candidateExp = candidate.getExperienceYears();
            }

            if (request.getCandidateSkills() != null && !request.getCandidateSkills().isEmpty()) {
                candSkills.addAll(request.getCandidateSkills());
            } else if (candidate.getSkills() != null && !candidate.getSkills().isBlank()) {
                candSkills.addAll(parseCandidateSkillsFromProjection(candidate.getSkills(), candidate.getExperienceYears()));
            }
        } else if (request.getCandidateSkills() != null) {
            candSkills.addAll(request.getCandidateSkills());
        }

        return matchingEngine.evaluateMatch(
                request.getJobId(),
                request.getCandidateId(),
                jobTitle,
                candidateName,
                jobReqs,
                candSkills,
                candidateExp,
                jobExp
        );
    }

    @Override
    public BatchSkillMatchResponseDto evaluateBatch(BatchSkillMatchRequest request, SearchPrincipal principal) {
        if (request == null || request.getJobId() == null) {
            throw new IllegalArgumentException("JobId is required for batch skill matching.");
        }

        JobSearchProjection job = jobRepository.findById(request.getJobId())
                .orElseThrow(() -> new IllegalArgumentException("Job posting not found with id: " + request.getJobId()));
        authorizeJobAccess(job, principal);

        List<JobSkillRequirementInputDto> jobReqs = (job.getSkills() != null && !job.getSkills().isBlank())
                ? parseSkillsFromProjection(job.getSkills())
                : Collections.emptyList();

        List<Long> candIds = (request.getCandidateIds() != null) ? request.getCandidateIds() : Collections.emptyList();
        List<SkillMatchResponseDto> evaluated = new ArrayList<>();

        for (Long cId : candIds) {
            try {
                CandidateSearchProjection cand = candidateRepository.findById(cId)
                        .or(() -> candidateRepository.findByUserId(cId))
                        .orElse(null);

                if (cand == null) continue;
                authorizeCandidateAccess(cand, principal);

                List<CandidateSkillInputDto> candSkills = (cand.getSkills() != null && !cand.getSkills().isBlank())
                        ? parseCandidateSkillsFromProjection(cand.getSkills(), cand.getExperienceYears())
                        : Collections.emptyList();

                SkillMatchResponseDto match = matchingEngine.evaluateMatch(
                        job.getId(),
                        cand.getId(),
                        job.getTitle() + " at " + job.getCompanyName(),
                        cand.getFullName(),
                        jobReqs,
                        candSkills,
                        cand.getExperienceYears(),
                        null
                );
                evaluated.add(match);
            } catch (Exception e) {
                log.warn("Skipping candidate {} in batch match due to: {}", cId, e.getMessage());
            }
        }

        // Sort descending by compositeScore
        evaluated.sort((a, b) -> Double.compare(
                b.getCoverage() != null ? b.getCoverage().getCompositeScore() : 0.0,
                a.getCoverage() != null ? a.getCoverage().getCompositeScore() : 0.0
        ));

        return BatchSkillMatchResponseDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle() + " at " + job.getCompanyName())
                .candidateCount(evaluated.size())
                .rankedCandidates(evaluated)
                .build();
    }

    @Override
    public List<SkillSynonymEntryDto> getSynonymRegistry() {
        return taxonomyRegistry.getAllEntries();
    }

    private List<JobSkillRequirementInputDto> parseSkillsFromProjection(String skillsStr) {
        String[] tokens = DELIMITER_PATTERN.split(skillsStr);
        List<JobSkillRequirementInputDto> list = new ArrayList<>();
        List<String> raw = Arrays.stream(tokens)
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();

        // Convention: First 65% are required, remaining are preferred
        int splitIndex = (int) Math.ceil(raw.size() * 0.65);
        for (int i = 0; i < raw.size(); i++) {
            SkillRequirementType type = (i < splitIndex)
                    ? SkillRequirementType.REQUIRED
                    : SkillRequirementType.PREFERRED;

            list.add(JobSkillRequirementInputDto.builder()
                    .skillName(raw.get(i))
                    .requirementType(type)
                    .build());
        }
        return list;
    }

    private List<CandidateSkillInputDto> parseCandidateSkillsFromProjection(String skillsStr, Integer expYears) {
        String[] tokens = DELIMITER_PATTERN.split(skillsStr);
        List<CandidateSkillInputDto> list = new ArrayList<>();
        Double defaultExp = (expYears != null && expYears > 0) ? (double) expYears : 2.0;

        for (String t : tokens) {
            String trimmed = t.trim();
            if (!trimmed.isBlank()) {
                list.add(CandidateSkillInputDto.builder()
                        .skillName(trimmed)
                        .proficiencyLevel("INTERMEDIATE")
                        .yearsOfExperience(defaultExp)
                        .verified(true)
                        .build());
            }
        }
        return list;
    }

    private void authorizeJobAccess(JobSearchProjection job, SearchPrincipal principal) {
        if (principal == null) return; // Permit public jobs if anonymous
        String role = principal.getRole() != null ? principal.getRole().toUpperCase(Locale.ROOT) : "";

        // Admin/SuperAdmin can view all
        if (role.contains("ADMIN") || role.contains("SUPER_ADMIN")) {
            return;
        }

        // Recruiter must belong to same company if not public
        if (role.contains("RECRUITER") && principal.getCompanyId() != null) {
            if (job.getCompanyId() != null && !job.getCompanyId().equals(principal.getCompanyId())) {
                // If job is closed or not active, prevent cross-company access
                if (!"ACTIVE".equalsIgnoreCase(job.getStatus())) {
                    throw new SecurityException("Access denied: Job posting belongs to another organization.");
                }
            }
        }
    }

    private void authorizeCandidateAccess(CandidateSearchProjection candidate, SearchPrincipal principal) {
        if (candidate.getPublicProfile() != null && candidate.getPublicProfile()) {
            return; // Public profile is visible
        }

        if (principal == null) {
            throw new SecurityException("Authentication required to access private candidate profile.");
        }

        String role = principal.getRole() != null ? principal.getRole().toUpperCase(Locale.ROOT) : "";
        if (role.contains("ADMIN") || role.contains("RECRUITER")) {
            return;
        }

        if (principal.getId() != null && principal.getId().equals(candidate.getUserId())) {
            return; // Candidate accessing their own profile
        }

        throw new SecurityException("Access denied: Private candidate profile requires recruiter or admin privileges.");
    }
}
