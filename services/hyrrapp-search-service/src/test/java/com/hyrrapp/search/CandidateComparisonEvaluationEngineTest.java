package com.hyrrapp.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.comparison.*;
import com.hyrrapp.search.crossprofile.CompetencyTaxonomyRegistry;
import com.hyrrapp.search.eligibility.*;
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
import com.hyrrapp.search.skillmatching.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("Module 70: Recruitment Search Result Comparison and Evaluation")
public class CandidateComparisonEvaluationEngineTest {

    private CompetencyTaxonomyRegistry competencyRegistry;
    private CandidateComparisonEvaluationEngine evaluationEngine;

    private JobSearchProjectionRepository jobRepository;
    private CandidateSearchProjectionRepository candidateRepository;
    private SavedCandidateComparisonRepository savedComparisonRepository;
    private RecruitmentSkillMatchingService skillMatchingService;
    private CandidateEligibilityService eligibilityService;
    private MatchExplanationService matchExplanationService;
    private ObjectMapper objectMapper;
    private DefaultCandidateComparisonService comparisonService;

    private JobSearchProjection testJob;
    private CandidateSearchProjection cand1;
    private CandidateSearchProjection cand2;
    private CandidateSearchProjection cand3;

    @BeforeEach
    void setUp() {
        SkillTaxonomyRegistry skillTaxonomyRegistry = new SkillTaxonomyRegistry();
        competencyRegistry = new CompetencyTaxonomyRegistry(skillTaxonomyRegistry);
        competencyRegistry.initCompetencies();
        evaluationEngine = new CandidateComparisonEvaluationEngine(competencyRegistry);

        jobRepository = mock(JobSearchProjectionRepository.class);
        candidateRepository = mock(CandidateSearchProjectionRepository.class);
        savedComparisonRepository = mock(SavedCandidateComparisonRepository.class);
        skillMatchingService = mock(RecruitmentSkillMatchingService.class);
        eligibilityService = mock(CandidateEligibilityService.class);
        matchExplanationService = mock(MatchExplanationService.class);
        objectMapper = new ObjectMapper();

        comparisonService = new DefaultCandidateComparisonService(
                evaluationEngine,
                jobRepository,
                candidateRepository,
                savedComparisonRepository,
                skillMatchingService,
                eligibilityService,
                matchExplanationService,
                objectMapper
        );

        testJob = JobSearchProjection.builder()
                .id(101L)
                .title("Senior Backend Engineer")
                .companyName("Acme Corp")
                .companyId(10L)
                .skills("Java, Spring Boot, PostgreSQL, Docker")
                .status("ACTIVE")
                .build();

        cand1 = CandidateSearchProjection.builder()
                .id(1L)
                .userId(1001L)
                .fullName("Alice Developer")
                .headline("Senior Java Engineer")
                .currentCompany("TechCorp")
                .location("Hyderabad")
                .skills("Java, Spring Boot, PostgreSQL, Kubernetes")
                .experienceYears(6)
                .publicProfile(true)
                .build();

        cand2 = CandidateSearchProjection.builder()
                .id(2L)
                .userId(1002L)
                .fullName("Bob Architect")
                .headline("Cloud Specialist")
                .currentCompany("CloudSol")
                .location("Bengaluru")
                .skills("Java, Spring Boot, AWS, Kafka")
                .experienceYears(8)
                .publicProfile(true)
                .build();

        cand3 = CandidateSearchProjection.builder()
                .id(3L)
                .userId(1003L)
                .fullName("Charlie Coder")
                .headline("Junior Backend Dev")
                .currentCompany("StartupCo")
                .location("Pune")
                .skills("Java, Python")
                .experienceYears(2)
                .publicProfile(true)
                .build();
    }

    @Nested
    @DisplayName("1. Multi-Candidate Evaluation & Side-by-Side Matrix")
    class EvaluationAndMatrixTests {

        @Test
        @DisplayName("Should evaluate candidate summaries and construct side-by-side matrix across 7 dimensions")
        void testMultiCandidateEvaluationSummaryAndMatrix() {
            List<CandidateSearchProjection> candidates = List.of(cand1, cand2, cand3);

            // Mock Skill Results
            Map<Long, SkillMatchResponseDto> skillResults = new HashMap<>();
            skillResults.put(1L, SkillMatchResponseDto.builder()
                    .candidateId(1L)
                    .coverage(SkillCoverageMetricsDto.builder()
                            .requiredSkillCoverage(75.0)
                            .matchedRequiredSkills(3)
                            .totalRequiredSkills(4)
                            .preferredSkillCoverage(50.0)
                            .matchedPreferredSkills(1)
                            .totalPreferredSkills(2)
                            .build())
                    .matches(List.of(
                            SkillMatchItemDto.builder().jobSkill("Java").candidateSkill("Java").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MATCHED).build(),
                            SkillMatchItemDto.builder().jobSkill("Spring Boot").candidateSkill("Spring Boot").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MATCHED).build(),
                            SkillMatchItemDto.builder().jobSkill("PostgreSQL").candidateSkill("PostgreSQL").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MATCHED).build(),
                            SkillMatchItemDto.builder().jobSkill("Docker").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MISSING).build()
                    ))
                    .missingRequiredSkills(List.of("Docker"))
                    .build());

            skillResults.put(2L, SkillMatchResponseDto.builder()
                    .candidateId(2L)
                    .coverage(SkillCoverageMetricsDto.builder()
                            .requiredSkillCoverage(50.0)
                            .matchedRequiredSkills(2)
                            .totalRequiredSkills(4)
                            .preferredSkillCoverage(100.0)
                            .matchedPreferredSkills(2)
                            .totalPreferredSkills(2)
                            .build())
                    .matches(List.of(
                            SkillMatchItemDto.builder().jobSkill("Java").candidateSkill("Java").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MATCHED).build(),
                            SkillMatchItemDto.builder().jobSkill("Spring Boot").candidateSkill("Spring Boot").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MATCHED).build(),
                            SkillMatchItemDto.builder().jobSkill("PostgreSQL").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MISSING).build(),
                            SkillMatchItemDto.builder().jobSkill("Docker").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MISSING).build()
                    ))
                    .missingRequiredSkills(List.of("PostgreSQL", "Docker"))
                    .build());

            skillResults.put(3L, SkillMatchResponseDto.builder()
                    .candidateId(3L)
                    .coverage(SkillCoverageMetricsDto.builder()
                            .requiredSkillCoverage(25.0)
                            .matchedRequiredSkills(1)
                            .totalRequiredSkills(4)
                            .preferredSkillCoverage(0.0)
                            .build())
                    .matches(List.of(
                            SkillMatchItemDto.builder().jobSkill("Java").candidateSkill("Java").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MATCHED).build(),
                            SkillMatchItemDto.builder().jobSkill("Spring Boot").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MISSING).build(),
                            SkillMatchItemDto.builder().jobSkill("PostgreSQL").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MISSING).build(),
                            SkillMatchItemDto.builder().jobSkill("Docker").requirementType(SkillRequirementType.REQUIRED).matchStatus(SkillMatchStatus.MISSING).build()
                    ))
                    .missingRequiredSkills(List.of("Spring Boot", "PostgreSQL", "Docker"))
                    .build());

            // Mock Eligibility Results
            Map<Long, CandidateEligibilityResponseDto> eligibilityResults = new HashMap<>();
            eligibilityResults.put(1L, CandidateEligibilityResponseDto.builder()
                    .candidateId(1L)
                    .overallStatus(EligibilityStatus.ELIGIBLE)
                    .experienceEvaluation(ExperienceEvaluationResultDto.builder().relevantExperienceYears(6.0).relevantExperienceStatus(ExperienceMatchStatus.MET).build())
                    .educationEvaluation(EducationEvaluationResultDto.builder().degreeMatched("B.Tech Computer Science").qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_MET).build())
                    .certificationEvaluation(CertificationEvaluationResultDto.builder().matchedRequired(1).matchedPreferred(0).build())
                    .build());

            eligibilityResults.put(2L, CandidateEligibilityResponseDto.builder()
                    .candidateId(2L)
                    .overallStatus(EligibilityStatus.ELIGIBLE)
                    .experienceEvaluation(ExperienceEvaluationResultDto.builder().relevantExperienceYears(8.0).relevantExperienceStatus(ExperienceMatchStatus.EXCEEDS).build())
                    .educationEvaluation(EducationEvaluationResultDto.builder().degreeMatched("M.S. Software Engineering").qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_MET).build())
                    .certificationEvaluation(CertificationEvaluationResultDto.builder().matchedRequired(0).matchedPreferred(1).build())
                    .build());

            eligibilityResults.put(3L, CandidateEligibilityResponseDto.builder()
                    .candidateId(3L)
                    .overallStatus(EligibilityStatus.INSUFFICIENT_INFORMATION)
                    .experienceEvaluation(ExperienceEvaluationResultDto.builder().relevantExperienceYears(2.0).relevantExperienceStatus(ExperienceMatchStatus.BELOW).build())
                    .educationEvaluation(EducationEvaluationResultDto.builder().qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_NOT_PROVIDED).build())
                    .certificationEvaluation(CertificationEvaluationResultDto.builder().build())
                    .build());

            // Mock Match Explanation Results
            Map<Long, CandidateMatchExplanationResponseDto> matchExplResults = new HashMap<>();
            matchExplResults.put(1L, CandidateMatchExplanationResponseDto.builder().candidateId(1L).overallMatchScore(88.5).matchQualityTier("STRONG").configurationVersion("v1.0.0").build());
            matchExplResults.put(2L, CandidateMatchExplanationResponseDto.builder().candidateId(2L).overallMatchScore(82.0).matchQualityTier("STRONG").configurationVersion("v1.0.0").build());
            matchExplResults.put(3L, CandidateMatchExplanationResponseDto.builder().candidateId(3L).overallMatchScore(45.0).matchQualityTier("WEAK").configurationVersion("v1.0.0").build());

            CandidateComparisonEvaluationResponseDto response = evaluationEngine.evaluateComparison(
                    testJob,
                    candidates,
                    skillResults,
                    eligibilityResults,
                    matchExplResults,
                    "Backend Engineering Comparison"
            );

            assertThat(response).isNotNull();
            assertThat(response.getCandidateCount()).isEqualTo(3);
            assertThat(response.getCandidates()).hasSize(3);

            // Verify Candidate 1 summary
            CandidateEvaluationSummaryDto s1 = response.getCandidates().stream().filter(c -> c.getCandidateId().equals(1L)).findFirst().orElseThrow();
            assertThat(s1.getOverallMatchScore()).isEqualTo(88.5);
            assertThat(s1.getEligibilityStatus()).isEqualTo(EligibilityStatus.ELIGIBLE);
            assertThat(s1.getRequiredSkillCoveragePercent()).isEqualTo(75.0);
            assertThat(s1.getRelevantExperienceYears()).isEqualTo(6.0);
            assertThat(s1.getVerifiedCertificationsCount()).isEqualTo(1);

            // Verify Matrix Rows contain all key dimensions
            List<ComparisonEvaluationDimension> dimensionsInMatrix = response.getMatrixRows().stream()
                    .map(ComparisonMatrixRowDto::getDimension)
                    .distinct()
                    .toList();

            assertThat(dimensionsInMatrix).contains(
                    ComparisonEvaluationDimension.MATCH_SCORE,
                    ComparisonEvaluationDimension.ELIGIBILITY,
                    ComparisonEvaluationDimension.REQUIRED_SKILLS,
                    ComparisonEvaluationDimension.PREFERRED_SKILLS,
                    ComparisonEvaluationDimension.TOTAL_EXPERIENCE,
                    ComparisonEvaluationDimension.RELEVANT_EXPERIENCE,
                    ComparisonEvaluationDimension.EDUCATION,
                    ComparisonEvaluationDimension.CERTIFICATIONS,
                    ComparisonEvaluationDimension.COMPETENCY_COVERAGE
            );

            // Verify a specific skill row: Java should be Satisfied for all 3
            ComparisonMatrixRowDto javaRow = response.getMatrixRows().stream()
                    .filter(r -> "Skill: Java".equalsIgnoreCase(r.getCriterionLabel()))
                    .findFirst().orElseThrow();
            assertThat(javaRow.getStatusPerCandidate().get(1L)).isEqualTo("SATISFIED");
            assertThat(javaRow.getStatusPerCandidate().get(2L)).isEqualTo("SATISFIED");
            assertThat(javaRow.getStatusPerCandidate().get(3L)).isEqualTo("SATISFIED");
        }
    }

    @Nested
    @DisplayName("2. Deterministic Comparative Insights")
    class ComparativeInsightTests {

        @Test
        @DisplayName("Should generate factual comparative insights (Shared, Unique, Gap, Experience, Data Gap)")
        void testComparativeInsightGeneration() {
            List<CandidateSearchProjection> candidates = List.of(cand1, cand2);

            Map<Long, SkillMatchResponseDto> skillResults = new HashMap<>();
            skillResults.put(1L, SkillMatchResponseDto.builder()
                    .candidateId(1L)
                    .coverage(SkillCoverageMetricsDto.builder().build())
                    .matches(List.of(
                            SkillMatchItemDto.builder().jobSkill("Java").candidateSkill("Java").matchStatus(SkillMatchStatus.MATCHED).build(),
                            SkillMatchItemDto.builder().jobSkill("Kubernetes").candidateSkill("Kubernetes").matchStatus(SkillMatchStatus.MATCHED).build(),
                            SkillMatchItemDto.builder().jobSkill("Docker").matchStatus(SkillMatchStatus.MISSING).build()
                    ))
                    .missingRequiredSkills(List.of("Docker"))
                    .build());

            skillResults.put(2L, SkillMatchResponseDto.builder()
                    .candidateId(2L)
                    .coverage(SkillCoverageMetricsDto.builder().build())
                    .matches(List.of(
                            SkillMatchItemDto.builder().jobSkill("Java").candidateSkill("Java").matchStatus(SkillMatchStatus.MATCHED).build(),
                            SkillMatchItemDto.builder().jobSkill("Kubernetes").matchStatus(SkillMatchStatus.MISSING).build(),
                            SkillMatchItemDto.builder().jobSkill("Docker").matchStatus(SkillMatchStatus.MISSING).build()
                    ))
                    .missingRequiredSkills(List.of("Docker", "Kubernetes"))
                    .build());

            Map<Long, CandidateEligibilityResponseDto> eligibilityResults = new HashMap<>();
            eligibilityResults.put(1L, CandidateEligibilityResponseDto.builder()
                    .candidateId(1L)
                    .overallStatus(EligibilityStatus.ELIGIBLE)
                    .experienceEvaluation(ExperienceEvaluationResultDto.builder().relevantExperienceYears(6.0).relevantExperienceStatus(ExperienceMatchStatus.MET).build())
                    .educationEvaluation(EducationEvaluationResultDto.builder().qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_MET).build())
                    .build());

            eligibilityResults.put(2L, CandidateEligibilityResponseDto.builder()
                    .candidateId(2L)
                    .overallStatus(EligibilityStatus.ELIGIBLE)
                    .experienceEvaluation(ExperienceEvaluationResultDto.builder().relevantExperienceYears(8.0).relevantExperienceStatus(ExperienceMatchStatus.EXCEEDS).build())
                    .educationEvaluation(EducationEvaluationResultDto.builder().qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_NOT_PROVIDED).build())
                    .build());

            Map<Long, CandidateMatchExplanationResponseDto> matchExplResults = new HashMap<>();
            matchExplResults.put(1L, CandidateMatchExplanationResponseDto.builder().candidateId(1L).overallMatchScore(85.0).matchQualityTier("STRONG").build());
            matchExplResults.put(2L, CandidateMatchExplanationResponseDto.builder().candidateId(2L).overallMatchScore(80.0).matchQualityTier("STRONG").build());

            CandidateComparisonEvaluationResponseDto response = evaluationEngine.evaluateComparison(
                    testJob,
                    candidates,
                    skillResults,
                    eligibilityResults,
                    matchExplResults,
                    "Insight Verification"
            );

            List<ComparativeInsightDto> insights = response.getInsights();
            assertThat(insights).isNotEmpty();

            // 1. Verify Shared Strength (Java present in both)
            boolean hasSharedJava = insights.stream().anyMatch(i -> i.getType() == ComparativeInsightType.SHARED_STRENGTH && i.getTitle().contains("Java"));
            assertThat(hasSharedJava).isTrue();

            // 2. Verify Unique Differentiator (Kubernetes only in Cand 1)
            boolean hasUniqueK8s = insights.stream().anyMatch(i -> i.getType() == ComparativeInsightType.UNIQUE_DIFFERENTIATOR && i.getTitle().contains("Kubernetes"));
            assertThat(hasUniqueK8s).isTrue();

            // 3. Verify Common Gap (Docker missing in both)
            boolean hasCommonGapDocker = insights.stream().anyMatch(i -> i.getType() == ComparativeInsightType.COMMON_GAP && i.getTitle().contains("Docker"));
            assertThat(hasCommonGapDocker).isTrue();

            // 4. Verify Experience Advantage (Cand 2 has 8 yrs)
            boolean hasExpAdvantage = insights.stream().anyMatch(i -> i.getType() == ComparativeInsightType.EXPERIENCE_ADVANTAGE && i.getCandidateIds().contains(2L));
            assertThat(hasExpAdvantage).isTrue();

            // 5. Verify Data Gap (Cand 2 has NOT_RECORDED education)
            boolean hasDataGap = insights.stream().anyMatch(i -> i.getType() == ComparativeInsightType.DATA_GAP && i.getCandidateIds().contains(2L));
            assertThat(hasDataGap).isTrue();
        }
    }

    @Nested
    @DisplayName("3. Cohort Limits and Validation")
    class ValidationAndLimitsTests {

        @Test
        @DisplayName("Should throw IllegalArgumentException if cohort size < 2")
        void testCohortUnderMinLimitThrows() {
            assertThatThrownBy(() -> evaluationEngine.evaluateComparison(testJob, List.of(cand1), Map.of(), Map.of(), Map.of(), "Single Candidate"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("between 2 and 10 candidates");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException if cohort size > 10")
        void testCohortOverMaxLimitThrows() {
            List<CandidateSearchProjection> elevenCandidates = new ArrayList<>();
            for (long i = 1; i <= 11; i++) {
                elevenCandidates.add(CandidateSearchProjection.builder().id(i).fullName("Cand " + i).build());
            }

            assertThatThrownBy(() -> evaluationEngine.evaluateComparison(testJob, elevenCandidates, Map.of(), Map.of(), Map.of(), "Too Many"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("between 2 and 10 candidates");
        }
    }

    @Nested
    @DisplayName("4. Saved Comparisons & Security Isolation")
    class SavedComparisonAndSecurityTests {

        @Test
        @DisplayName("Should save candidate comparison snapshot and enforce tenant ownership")
        void testSaveComparisonAndTenantEnforcement() {
            SearchPrincipal principal = SearchPrincipal.of(100L, "recruiter@acme.com", "ROLE_RECRUITER", 10L);

            when(jobRepository.findById(101L)).thenReturn(Optional.of(testJob));
            when(candidateRepository.findById(1L)).thenReturn(Optional.of(cand1));
            when(candidateRepository.findById(2L)).thenReturn(Optional.of(cand2));

            SavedCandidateComparison mockSaved = SavedCandidateComparison.builder()
                    .id(501L)
                    .comparisonId("cmp_test1234567890")
                    .name("Q4 Senior Hiring Cohort")
                    .jobId(101L)
                    .jobTitle("Senior Backend Engineer")
                    .candidateIdsJson("[1, 2]")
                    .candidateCount(2)
                    .tenantId(10L)
                    .ownerUserId(100L)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(savedComparisonRepository.save(any(SavedCandidateComparison.class))).thenReturn(mockSaved);

            SaveCandidateComparisonRequest req = SaveCandidateComparisonRequest.builder()
                    .jobId(101L)
                    .candidateIds(List.of(1L, 2L))
                    .name("Q4 Senior Hiring Cohort")
                    .description("Top candidates for senior requisition")
                    .build();

            SavedCandidateComparisonDto result = comparisonService.saveComparison(req, principal);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(501L);
            assertThat(result.getName()).isEqualTo("Q4 Senior Hiring Cohort");
            assertThat(result.getCandidateCount()).isEqualTo(2);

            verify(savedComparisonRepository, times(1)).save(any(SavedCandidateComparison.class));
        }

        @Test
        @DisplayName("Should reject job comparison if job belongs to another tenant")
        void testCrossTenantJobRejection() {
            SearchPrincipal foreignPrincipal = SearchPrincipal.of(200L, "recruiter@foreign.com", "ROLE_RECRUITER", 999L);
            JobSearchProjection foreignJob = JobSearchProjection.builder()
                    .id(999L)
                    .title("Secret Job")
                    .companyId(888L) // Different company
                    .status("DRAFT") // Non-active
                    .build();

            when(jobRepository.findById(999L)).thenReturn(Optional.of(foreignJob));

            CandidateComparisonEvaluationRequest req = CandidateComparisonEvaluationRequest.builder()
                    .jobId(999L)
                    .candidateIds(List.of(1L, 2L))
                    .build();

            assertThatThrownBy(() -> comparisonService.evaluateComparison(req, foreignPrincipal))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Access denied");
        }
    }

    @Nested
    @DisplayName("5. CSV Report Export Verification")
    class CsvExportTests {

        @Test
        @DisplayName("Should generate RFC-4180 compliant CSV export containing headers, matrix rows, and insights")
        void testCsvReportExport() {
            SearchPrincipal principal = SearchPrincipal.of(100L, "recruiter@acme.com", "ROLE_RECRUITER", 10L);

            when(jobRepository.findById(101L)).thenReturn(Optional.of(testJob));
            when(candidateRepository.findById(1L)).thenReturn(Optional.of(cand1));
            when(candidateRepository.findById(2L)).thenReturn(Optional.of(cand2));

            when(skillMatchingService.evaluateMatch(any(), any())).thenReturn(
                    SkillMatchResponseDto.builder()
                            .candidateId(1L)
                            .coverage(SkillCoverageMetricsDto.builder()
                                    .requiredSkillCoverage(100.0)
                                    .matchedRequiredSkills(2)
                                    .totalRequiredSkills(2)
                                    .build())
                            .matches(List.of(SkillMatchItemDto.builder().jobSkill("Java").candidateSkill("Java").matchStatus(SkillMatchStatus.MATCHED).build()))
                            .build()
            );

            when(eligibilityService.evaluateCandidateEligibility(any(), any())).thenReturn(
                    CandidateEligibilityResponseDto.builder()
                            .candidateId(1L)
                            .overallStatus(EligibilityStatus.ELIGIBLE)
                            .experienceEvaluation(ExperienceEvaluationResultDto.builder().relevantExperienceYears(6.0).relevantExperienceStatus(ExperienceMatchStatus.MET).build())
                            .build()
            );

            when(matchExplanationService.evaluateMatchExplanation(any(), any())).thenReturn(
                    CandidateMatchExplanationResponseDto.builder()
                            .candidateId(1L)
                            .overallMatchScore(90.0)
                            .matchQualityTier("STRONG")
                            .configurationVersion("v1.0.0")
                            .build()
            );

            CandidateComparisonEvaluationRequest req = CandidateComparisonEvaluationRequest.builder()
                    .jobId(101L)
                    .candidateIds(List.of(1L, 2L))
                    .comparisonName("Executive Candidate Export")
                    .build();

            byte[] csvBytes = comparisonService.exportComparisonCsv(req, principal);

            assertThat(csvBytes).isNotNull().isNotEmpty();
            String csvText = new String(csvBytes, StandardCharsets.UTF_8);

            // Assert CSV Metadata
            assertThat(csvText).contains("HirrApp HUSP — Candidate Comparison & Evaluation Report");
            assertThat(csvText).contains("Senior Backend Engineer");
            assertThat(csvText).contains("Executive Candidate Export");

            // Assert Candidate Columns
            assertThat(csvText).contains("Alice Developer");
            assertThat(csvText).contains("Bob Architect");

            // Assert Dimensions & Insights
            assertThat(csvText).contains("Evaluation Dimension");
            assertThat(csvText).contains("Comparative Insights & Observations");
            assertThat(csvText).contains("Disclaimer:");
        }
    }
}
