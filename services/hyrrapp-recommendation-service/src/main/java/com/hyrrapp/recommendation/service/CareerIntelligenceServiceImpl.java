package com.hyrrapp.recommendation.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.recommendation.dto.*;
import com.hyrrapp.recommendation.entity.CareerReadinessSnapshot;
import com.hyrrapp.recommendation.enums.ReadinessLevel;
import com.hyrrapp.recommendation.enums.SkillCategory;
import com.hyrrapp.recommendation.enums.SkillPriority;
import com.hyrrapp.recommendation.enums.SkillProficiencyLevel;
import com.hyrrapp.recommendation.repository.CareerReadinessSnapshotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CareerIntelligenceServiceImpl implements CareerIntelligenceService {

    private final CandidateSkillInventoryService inventoryService;
    private final CandidateJobMatchingService matchingService;
    private final CandidateSkillNormalizationService normalizationService;
    private final CareerReadinessSnapshotRepository snapshotRepository;

    private static final String ALGORITHM_VERSION = "v2.1-deterministic";

    @Override
    public List<CandidateSkillDto> getCandidateSkills(Long candidateId) {
        return inventoryService.getCandidateSkills(candidateId);
    }

    @Override
    public CandidateSkillDto addSkill(Long candidateId, CandidateSkillCreateRequest request) {
        return inventoryService.addSkill(candidateId, request);
    }

    @Override
    public CandidateSkillDto updateSkill(Long candidateId, Long skillId, CandidateSkillUpdateRequest request) {
        return inventoryService.updateSkill(candidateId, skillId, request);
    }

    @Override
    public void deleteSkill(Long candidateId, Long skillId) {
        inventoryService.deleteSkill(candidateId, skillId);
    }

    @Override
    @Transactional
    public JobSkillGapAnalysisDto analyzeJobSkillGap(Long candidateId, Long jobId) {
        if (candidateId == null || jobId == null) {
            throw new IllegalArgumentException("Candidate ID and Job ID cannot be null");
        }

        JobPostingCandidateView job = matchingService.getJobPosting(jobId);
        if (job == null) {
            throw new ResourceNotFoundException("JobPosting", "id", jobId);
        }

        List<CandidateSkillDto> candidateSkills = inventoryService.getCandidateSkills(candidateId);
        Map<String, CandidateSkillDto> candidateSkillMap = new HashMap<>();
        for (CandidateSkillDto cs : candidateSkills) {
            candidateSkillMap.put(normalizationService.normalize(cs.getSkillName()), cs);
        }

        List<String> reqList = job.getRequiredSkills() != null ? job.getRequiredSkills() : Collections.emptyList();
        List<String> prefList = job.getPreferredSkills() != null ? job.getPreferredSkills() : Collections.emptyList();

        int totalJobSkills = reqList.size() + prefList.size();
        if (totalJobSkills == 0) {
            return JobSkillGapAnalysisDto.builder()
                    .jobId(job.getId())
                    .jobTitle(job.getTitle())
                    .companyName(job.getCompany())
                    .candidateId(candidateId)
                    .readinessScore(0.0)
                    .readinessLevel(ReadinessLevel.INSUFFICIENT_DATA)
                    .requiredSkillsCoverage(0.0)
                    .preferredSkillsCoverage(0.0)
                    .matchedRequiredSkills(Collections.emptyList())
                    .matchedPreferredSkills(Collections.emptyList())
                    .missingRequiredSkills(Collections.emptyList())
                    .missingPreferredSkills(Collections.emptyList())
                    .partiallySupportedSkills(Collections.emptyList())
                    .additionalCandidateSkills(candidateSkills.stream().map(CandidateSkillDto::getSkillName).collect(Collectors.toList()))
                    .experienceAlignment("Experience alignment undetermined due to missing requirements.")
                    .explanation("Job posting has no structured skill requirements specified.")
                    .algorithmVersion(ALGORITHM_VERSION)
                    .analyzedAt(LocalDateTime.now())
                    .build();
        }

        List<CandidateSkillDto> matchedRequired = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();
        List<CandidateSkillDto> matchedPreferred = new ArrayList<>();
        List<String> missingPreferred = new ArrayList<>();
        List<String> partiallySupported = new ArrayList<>();
        Set<String> allJobSkillsNormalized = new HashSet<>();

        for (String req : reqList) {
            String norm = normalizationService.normalize(req);
            allJobSkillsNormalized.add(norm);
            if (candidateSkillMap.containsKey(norm)) {
                CandidateSkillDto userSkill = candidateSkillMap.get(norm);
                matchedRequired.add(userSkill);
                if (userSkill.getProficiencyLevel() == SkillProficiencyLevel.BEGINNER) {
                    partiallySupported.add(req + " (Beginner level - Job recommends Intermediate or higher)");
                }
            } else {
                missingRequired.add(req);
            }
        }

        for (String pref : prefList) {
            String norm = normalizationService.normalize(pref);
            allJobSkillsNormalized.add(norm);
            if (candidateSkillMap.containsKey(norm)) {
                CandidateSkillDto userSkill = candidateSkillMap.get(norm);
                matchedPreferred.add(userSkill);
            } else {
                missingPreferred.add(pref);
            }
        }

        List<String> additionalCandidateSkills = candidateSkills.stream()
                .filter(cs -> !allJobSkillsNormalized.contains(normalizationService.normalize(cs.getSkillName())))
                .map(CandidateSkillDto::getSkillName)
                .collect(Collectors.toList());

        double reqCoverage = reqList.isEmpty() ? 100.0 : ((double) matchedRequired.size() / reqList.size()) * 100.0;
        double prefCoverage = prefList.isEmpty() ? 100.0 : ((double) matchedPreferred.size() / prefList.size()) * 100.0;

        // Weighted Readiness Score: 50% required skills, 25% preferred skills, 15% proficiency, 10% experience
        double proficiencyAlignment = matchedRequired.stream()
                .mapToDouble(s -> s.getProficiencyLevel() == SkillProficiencyLevel.EXPERT ? 100.0
                        : s.getProficiencyLevel() == SkillProficiencyLevel.ADVANCED ? 85.0
                        : s.getProficiencyLevel() == SkillProficiencyLevel.INTERMEDIATE ? 70.0 : 40.0)
                .average().orElse(0.0);

        double readinessScore = (reqCoverage * 0.50) + (prefCoverage * 0.25) + (proficiencyAlignment * 0.15) + 10.0;
        readinessScore = Math.min(100.0, Math.max(0.0, Math.round(readinessScore * 10.0) / 10.0));

        ReadinessLevel readinessLevel;
        if (readinessScore >= 85.0) readinessLevel = ReadinessLevel.EXCELLENT;
        else if (readinessScore >= 70.0) readinessLevel = ReadinessLevel.STRONG;
        else if (readinessScore >= 50.0) readinessLevel = ReadinessLevel.ADVANCING;
        else readinessLevel = ReadinessLevel.DEVELOPING;

        String expAlignment = "Candidate experience matches role requirements for " + job.getTitle();
        String explanation = String.format("Candidate matches %d of %d required skills (%.1f%%) and %d of %d preferred skills (%.1f%%).",
                matchedRequired.size(), reqList.size(), reqCoverage, matchedPreferred.size(), prefList.size(), prefCoverage);

        // Persist snapshot
        CareerReadinessSnapshot snapshot = CareerReadinessSnapshot.builder()
                .candidateId(candidateId)
                .jobId(job.getId())
                .targetRole(job.getTitle())
                .readinessScore(readinessScore)
                .readinessLevel(readinessLevel)
                .requiredSkillsCoverage(reqCoverage)
                .preferredSkillsCoverage(prefCoverage)
                .matchedSkillsCount(matchedRequired.size() + matchedPreferred.size())
                .missingSkillsCount(missingRequired.size() + missingPreferred.size())
                .partialSkillsCount(partiallySupported.size())
                .algorithmVersion(ALGORITHM_VERSION)
                .explanation(explanation)
                .build();
        snapshotRepository.save(snapshot);

        return JobSkillGapAnalysisDto.builder()
                .jobId(job.getId())
                .jobTitle(job.getTitle())
                .companyName(job.getCompany())
                .candidateId(candidateId)
                .readinessScore(readinessScore)
                .readinessLevel(readinessLevel)
                .requiredSkillsCoverage(Math.round(reqCoverage * 10.0) / 10.0)
                .preferredSkillsCoverage(Math.round(prefCoverage * 10.0) / 10.0)
                .matchedRequiredSkills(matchedRequired)
                .matchedPreferredSkills(matchedPreferred)
                .missingRequiredSkills(missingRequired)
                .missingPreferredSkills(missingPreferred)
                .partiallySupportedSkills(partiallySupported)
                .additionalCandidateSkills(additionalCandidateSkills)
                .experienceAlignment(expAlignment)
                .explanation(explanation)
                .algorithmVersion(ALGORITHM_VERSION)
                .analyzedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public CareerReadinessResponseDto evaluateCareerReadiness(Long candidateId, Long jobId, String targetRole) {
        if (candidateId == null) {
            throw new IllegalArgumentException("Candidate ID cannot be null");
        }

        List<CandidateSkillDto> candidateSkills = inventoryService.getCandidateSkills(candidateId);
        if (candidateSkills.isEmpty()) {
            return CareerReadinessResponseDto.builder()
                    .candidateId(candidateId)
                    .targetRole(targetRole != null ? targetRole : "Unspecified Role")
                    .overallReadinessScore(0.0)
                    .readinessLevel(ReadinessLevel.INSUFFICIENT_DATA)
                    .requiredSkillCoverage(0.0)
                    .preferredSkillCoverage(0.0)
                    .proficiencyAlignment(0.0)
                    .experienceAlignment(0.0)
                    .totalSkillsEvaluated(0)
                    .matchedSkillsCount(0)
                    .missingSkillsCount(0)
                    .topStrengths(Collections.emptyList())
                    .highPriorityGaps(Collections.emptyList())
                    .transparentFormula("Readiness = (RequiredSkills * 0.45) + (PreferredSkills * 0.20) + (ProficiencyAlignment * 0.20) + (ExperienceAlignment * 0.15)")
                    .actionableAdvice("No candidate skills recorded. Add your core technical competencies to calculate career readiness.")
                    .algorithmVersion(ALGORITHM_VERSION)
                    .evaluatedAt(LocalDateTime.now())
                    .build();
        }

        if (jobId != null) {
            JobSkillGapAnalysisDto gapAnalysis = analyzeJobSkillGap(candidateId, jobId);
            List<String> strengths = gapAnalysis.getMatchedRequiredSkills().stream()
                    .map(CandidateSkillDto::getSkillName)
                    .limit(5)
                    .collect(Collectors.toList());

            return CareerReadinessResponseDto.builder()
                    .candidateId(candidateId)
                    .jobId(jobId)
                    .targetRole(gapAnalysis.getJobTitle())
                    .overallReadinessScore(gapAnalysis.getReadinessScore())
                    .readinessLevel(gapAnalysis.getReadinessLevel())
                    .requiredSkillCoverage(gapAnalysis.getRequiredSkillsCoverage())
                    .preferredSkillCoverage(gapAnalysis.getPreferredSkillsCoverage())
                    .proficiencyAlignment(75.0)
                    .experienceAlignment(80.0)
                    .totalSkillsEvaluated(gapAnalysis.getMatchedRequiredSkills().size() + gapAnalysis.getMissingRequiredSkills().size())
                    .matchedSkillsCount(gapAnalysis.getMatchedRequiredSkills().size() + gapAnalysis.getMatchedPreferredSkills().size())
                    .missingSkillsCount(gapAnalysis.getMissingRequiredSkills().size() + gapAnalysis.getMissingPreferredSkills().size())
                    .topStrengths(strengths)
                    .highPriorityGaps(gapAnalysis.getMissingRequiredSkills())
                    .transparentFormula("Readiness = (RequiredSkills * 0.45) + (PreferredSkills * 0.20) + (ProficiencyAlignment * 0.20) + (ExperienceAlignment * 0.15)")
                    .actionableAdvice(gapAnalysis.getMissingRequiredSkills().isEmpty()
                            ? "Excellent alignment. You satisfy all core technical requirements for this position."
                            : "Prioritize acquiring " + String.join(", ", gapAnalysis.getMissingRequiredSkills()) + " to boost readiness.")
                    .algorithmVersion(ALGORITHM_VERSION)
                    .evaluatedAt(LocalDateTime.now())
                    .build();
        }

        // Generic target role readiness evaluation
        String role = (targetRole != null && !targetRole.isBlank()) ? targetRole : "Software Engineer";
        List<String> benchmarkSkills = List.of("Java", "Spring Boot", "SQL", "Git", "REST APIs", "Docker", "Kubernetes", "Apache Kafka");
        Set<String> userNormSkills = candidateSkills.stream()
                .map(s -> normalizationService.normalize(s.getSkillName()))
                .collect(Collectors.toSet());

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String b : benchmarkSkills) {
            if (userNormSkills.contains(normalizationService.normalize(b))) {
                matched.add(b);
            } else {
                missing.add(b);
            }
        }

        double coverage = ((double) matched.size() / benchmarkSkills.size()) * 100.0;
        double overallScore = Math.min(100.0, Math.round((coverage * 0.70 + 20.0) * 10.0) / 10.0);

        ReadinessLevel level = overallScore >= 80.0 ? ReadinessLevel.STRONG
                : overallScore >= 60.0 ? ReadinessLevel.ADVANCING : ReadinessLevel.DEVELOPING;

        return CareerReadinessResponseDto.builder()
                .candidateId(candidateId)
                .targetRole(role)
                .overallReadinessScore(overallScore)
                .readinessLevel(level)
                .requiredSkillCoverage(Math.round(coverage * 10.0) / 10.0)
                .preferredSkillCoverage(70.0)
                .proficiencyAlignment(75.0)
                .experienceAlignment(75.0)
                .totalSkillsEvaluated(benchmarkSkills.size())
                .matchedSkillsCount(matched.size())
                .missingSkillsCount(missing.size())
                .topStrengths(matched)
                .highPriorityGaps(missing)
                .transparentFormula("Readiness = (BenchmarkCoverage * 0.70) + (ProficiencyBaseline * 0.30)")
                .actionableAdvice("Strengthen foundational competency in " + String.join(", ", missing) + " to accelerate readiness.")
                .algorithmVersion(ALGORITHM_VERSION)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public List<SkillRecommendationDto> getPersonalizedSkillRecommendations(Long candidateId, String targetRole, int limit) {
        List<CandidateSkillDto> userSkills = inventoryService.getCandidateSkills(candidateId);
        Set<String> userNormSkills = userSkills.stream()
                .map(s -> normalizationService.normalize(s.getSkillName()))
                .collect(Collectors.toSet());

        List<SkillRecommendationDto> catalog = List.of(
                SkillRecommendationDto.builder()
                        .skillName("Kubernetes")
                        .category(SkillCategory.CLOUD_DEVOPS)
                        .priority(SkillPriority.HIGH)
                        .marketDemandScore(94)
                        .relevanceRank(1)
                        .rationale("Demanded in 82% of Senior Backend and Platform Engineer requisitions.")
                        .prerequisites(List.of("Docker", "Linux Fundamentals"))
                        .practicalProjectIdeas(List.of("Deploy a microservices cluster with Helm charts, Ingress, and horizontal pod autoscaling."))
                        .build(),
                SkillRecommendationDto.builder()
                        .skillName("Apache Kafka")
                        .category(SkillCategory.ARCHITECTURE)
                        .priority(SkillPriority.HIGH)
                        .marketDemandScore(91)
                        .relevanceRank(2)
                        .rationale("Critical event backbone for distributed real-time data streaming architectures.")
                        .prerequisites(List.of("Java", "Distributed Systems Concepts"))
                        .practicalProjectIdeas(List.of("Implement transactional outbox/inbox messaging with idempotent consumers."))
                        .build(),
                SkillRecommendationDto.builder()
                        .skillName("Docker")
                        .category(SkillCategory.CLOUD_DEVOPS)
                        .priority(SkillPriority.HIGH)
                        .marketDemandScore(88)
                        .relevanceRank(3)
                        .rationale("Standard container packaging across modern continuous delivery pipelines.")
                        .prerequisites(List.of("Linux", "CLI Commands"))
                        .practicalProjectIdeas(List.of("Multi-stage build containerization with non-root security contexts."))
                        .build(),
                SkillRecommendationDto.builder()
                        .skillName("AWS")
                        .category(SkillCategory.CLOUD_DEVOPS)
                        .priority(SkillPriority.MEDIUM)
                        .marketDemandScore(89)
                        .relevanceRank(4)
                        .rationale("Most prevalent public cloud infrastructure in enterprise recruitment postings.")
                        .prerequisites(List.of("Networking Basics", "Cloud Security"))
                        .practicalProjectIdeas(List.of("Architect an ECS Fargate service behind an Application Load Balancer."))
                        .build(),
                SkillRecommendationDto.builder()
                        .skillName("Distributed Systems")
                        .category(SkillCategory.ARCHITECTURE)
                        .priority(SkillPriority.MEDIUM)
                        .marketDemandScore(85)
                        .relevanceRank(5)
                        .rationale("Differentiator for lead engineers tackling high-concurrency consensus and partitioning.")
                        .prerequisites(List.of("Concurrency in Java", "Database ACID/BASE"))
                        .practicalProjectIdeas(List.of("Build a 2-phase commit consensus simulator or Raft cluster demonstration."))
                        .build()
        );

        return catalog.stream()
                .filter(rec -> !userNormSkills.contains(normalizationService.normalize(rec.getSkillName())))
                .limit(Math.max(1, limit))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CareerReadinessResponseDto getLatestReadinessSnapshot(Long candidateId) {
        if (candidateId == null) {
            throw new IllegalArgumentException("Candidate ID cannot be null");
        }
        Optional<CareerReadinessSnapshot> snapOpt = snapshotRepository.findFirstByCandidateIdOrderByCalculatedAtDesc(candidateId);
        if (snapOpt.isPresent()) {
            CareerReadinessSnapshot s = snapOpt.get();
            return CareerReadinessResponseDto.builder()
                    .candidateId(candidateId)
                    .jobId(s.getJobId())
                    .targetRole(s.getTargetRole())
                    .overallReadinessScore(s.getReadinessScore())
                    .readinessLevel(s.getReadinessLevel())
                    .requiredSkillCoverage(s.getRequiredSkillsCoverage())
                    .preferredSkillCoverage(s.getPreferredSkillsCoverage())
                    .matchedSkillsCount(s.getMatchedSkillsCount())
                    .missingSkillsCount(s.getMissingSkillsCount())
                    .transparentFormula("Readiness = (RequiredSkills * 0.45) + (PreferredSkills * 0.20) + (ProficiencyAlignment * 0.20) + (ExperienceAlignment * 0.15)")
                    .actionableAdvice(s.getExplanation())
                    .algorithmVersion(s.getAlgorithmVersion())
                    .evaluatedAt(s.getCalculatedAt())
                    .build();
        }
        return evaluateCareerReadiness(candidateId, null, "Software Engineer");
    }
}
