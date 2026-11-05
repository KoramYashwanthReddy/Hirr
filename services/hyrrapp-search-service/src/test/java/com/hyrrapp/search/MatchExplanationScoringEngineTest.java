package com.hyrrapp.search;

import com.hyrrapp.search.eligibility.*;
import com.hyrrapp.search.matchexplanation.*;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.skillmatching.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 68: Candidate Match Explanation and Evidence-Based Scoring")
class MatchExplanationScoringEngineTest {

    private MatchExplanationScoringEngine engine;
    private MatchScoringConfigDto defaultConfig;

    @Mock
    private JobSearchProjectionRepository jobRepository;
    @Mock
    private CandidateSearchProjectionRepository candidateRepository;
    @Mock
    private RecruitmentSkillMatchingService skillMatchingService;
    @Mock
    private CandidateEligibilityService eligibilityService;

    private DefaultMatchExplanationService matchExplanationService;

    @BeforeEach
    void setUp() {
        engine = new MatchExplanationScoringEngine();
        defaultConfig = MatchScoringConfigDto.builder().build();
        matchExplanationService = new DefaultMatchExplanationService(
                engine,
                jobRepository,
                candidateRepository,
                skillMatchingService,
                eligibilityService
        );
    }

    @Nested
    @DisplayName("1. Multi-Dimensional Score Calculation & Weights")
    class ScoreCalculationTests {

        @Test
        @DisplayName("TC-68-01: Perfect candidate satisfies all 5 dimensions -> 100.0 score (EXCELLENT_MATCH)")
        void testPerfectMatch() {
            SkillMatchResponseDto skillMatch = SkillMatchResponseDto.builder()
                    .coverage(SkillCoverageMetricsDto.builder()
                            .totalRequiredSkills(2)
                            .matchedRequiredSkills(2)
                            .requiredSkillCoverage(100.0)
                            .totalPreferredSkills(1)
                            .matchedPreferredSkills(1)
                            .preferredSkillCoverage(100.0)
                            .build())
                    .matches(List.of(
                            SkillMatchItemDto.builder().jobSkill("Java").candidateSkill("Java").requirementType(SkillRequirementType.REQUIRED).matchingMethod(SkillMatchMethod.EXACT).build(),
                            SkillMatchItemDto.builder().jobSkill("Spring Boot").candidateSkill("Spring Boot").requirementType(SkillRequirementType.REQUIRED).matchingMethod(SkillMatchMethod.EXACT).build(),
                            SkillMatchItemDto.builder().jobSkill("Docker").candidateSkill("Docker").requirementType(SkillRequirementType.PREFERRED).matchingMethod(SkillMatchMethod.EXACT).build()
                    ))
                    .build();

            CandidateEligibilityResponseDto eligibility = CandidateEligibilityResponseDto.builder()
                    .overallStatus(EligibilityStatus.ELIGIBLE)
                    .experienceEvaluation(ExperienceEvaluationResultDto.builder()
                            .totalExperienceYears(6.0)
                            .totalExperienceStatus(ExperienceMatchStatus.EXCEEDS)
                            .relevantExperienceYears(5.0)
                            .relevantExperienceStatus(ExperienceMatchStatus.MET)
                            .build())
                    .educationEvaluation(EducationEvaluationResultDto.builder()
                            .highestCompletedLevel(QualificationLevel.MASTERS)
                            .qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_MET)
                            .build())
                    .certificationEvaluation(CertificationEvaluationResultDto.builder()
                            .totalRequired(1)
                            .matchedRequired(1)
                            .expiredCount(0)
                            .build())
                    .build();

            CandidateMatchExplanationResponseDto res = engine.buildMatchExplanation(
                    1L, 10L, "John Doe", "Senior Engineer", skillMatch, eligibility, defaultConfig);

            assertThat(res.getOverallMatchScore()).isEqualTo(100.0);
            assertThat(res.getMatchQualityTier()).isEqualTo("EXCELLENT_MATCH");
            assertThat(res.isEligible()).isTrue();
            assertThat(res.getEligibilityStatus()).isEqualTo(EligibilityStatus.ELIGIBLE);
            assertThat(res.getCalculationFormula()).contains("Overall Score = ");
            assertThat(res.getUnmetMandatoryReasons()).isEmpty();
            assertThat(res.getRequirementCounts().getSatisfiedRequired()).isGreaterThanOrEqualTo(4);
        }

        @Test
        @DisplayName("TC-68-02: Missing required skill reduces score and logs unmet mandatory reason")
        void testMissingRequiredSkill() {
            SkillMatchResponseDto skillMatch = SkillMatchResponseDto.builder()
                    .coverage(SkillCoverageMetricsDto.builder()
                            .totalRequiredSkills(2)
                            .matchedRequiredSkills(1)
                            .missingRequiredSkills(1)
                            .requiredSkillCoverage(50.0)
                            .totalPreferredSkills(0)
                            .build())
                    .matchedRequiredSkills(List.of("Java"))
                    .missingRequiredSkills(List.of("PostgreSQL"))
                    .build();

            CandidateEligibilityResponseDto eligibility = CandidateEligibilityResponseDto.builder()
                    .overallStatus(EligibilityStatus.ELIGIBLE)
                    .experienceEvaluation(ExperienceEvaluationResultDto.builder().relevantExperienceStatus(ExperienceMatchStatus.MET).build())
                    .educationEvaluation(EducationEvaluationResultDto.builder().qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_MET).build())
                    .build();

            CandidateMatchExplanationResponseDto res = engine.buildMatchExplanation(
                    1L, 10L, "John Doe", "Senior Engineer", skillMatch, eligibility, defaultConfig);

            assertThat(res.getOverallMatchScore()).isLessThan(100.0);
            assertThat(res.getUnmetMandatoryReasons()).contains("Mandatory required skill missing: PostgreSQL");
            assertThat(res.getMissingRequirements()).anyMatch(ev -> ev.getRequirementRef().equals("PostgreSQL"));
        }

        @Test
        @DisplayName("TC-68-03: Missing preferred skill does NOT cause mandatory failure")
        void testMissingPreferredSkillOnly() {
            SkillMatchResponseDto skillMatch = SkillMatchResponseDto.builder()
                    .coverage(SkillCoverageMetricsDto.builder()
                            .totalRequiredSkills(1)
                            .matchedRequiredSkills(1)
                            .requiredSkillCoverage(100.0)
                            .totalPreferredSkills(1)
                            .matchedPreferredSkills(0)
                            .missingPreferredSkills(1)
                            .preferredSkillCoverage(0.0)
                            .build())
                    .missingPreferredSkills(List.of("Kubernetes"))
                    .build();

            CandidateEligibilityResponseDto eligibility = CandidateEligibilityResponseDto.builder()
                    .overallStatus(EligibilityStatus.ELIGIBLE)
                    .experienceEvaluation(ExperienceEvaluationResultDto.builder().relevantExperienceStatus(ExperienceMatchStatus.MET).build())
                    .educationEvaluation(EducationEvaluationResultDto.builder().qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_MET).build())
                    .build();

            CandidateMatchExplanationResponseDto res = engine.buildMatchExplanation(
                    1L, 10L, "John Doe", "Engineer", skillMatch, eligibility, defaultConfig);

            assertThat(res.isEligible()).isTrue();
            assertThat(res.getUnmetMandatoryReasons()).isEmpty();
            assertThat(res.getRequirementCounts().getMissingPreferred()).isEqualTo(1);
        }

        @Test
        @DisplayName("TC-68-04: Non-applicable dimensions (0 preferred skills, 0 certs) trigger weight normalization")
        void testWeightNormalizationForNonApplicableDimensions() {
            SkillMatchResponseDto skillMatch = SkillMatchResponseDto.builder()
                    .coverage(SkillCoverageMetricsDto.builder()
                            .totalRequiredSkills(2)
                            .matchedRequiredSkills(2)
                            .requiredSkillCoverage(100.0)
                            .totalPreferredSkills(0) // non-applicable
                            .build())
                    .build();

            CandidateEligibilityResponseDto eligibility = CandidateEligibilityResponseDto.builder()
                    .overallStatus(EligibilityStatus.ELIGIBLE)
                    .experienceEvaluation(ExperienceEvaluationResultDto.builder().relevantExperienceStatus(ExperienceMatchStatus.MET).build())
                    .educationEvaluation(EducationEvaluationResultDto.builder().qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_MET).build())
                    .certificationEvaluation(CertificationEvaluationResultDto.builder().totalRequired(0).totalPreferred(0).build()) // non-applicable
                    .build();

            CandidateMatchExplanationResponseDto res = engine.buildMatchExplanation(
                    1L, 10L, "Jane Doe", "Backend Developer", skillMatch, eligibility, defaultConfig);

            // Sum of applicable weights (Required: 0.35, Exp: 0.25, Edu: 0.15 = 0.75) normalized to 1.00
            assertThat(res.getOverallMatchScore()).isEqualTo(100.0);
            DimensionScoreDto pref = res.getDimensionScores().get(MatchScoringDimension.PREFERRED_SKILLS);
            assertThat(pref.isApplicable()).isFalse();
            DimensionScoreDto cert = res.getDimensionScores().get(MatchScoringDimension.CERTIFICATIONS);
            assertThat(cert.isApplicable()).isFalse();
        }

        @Test
        @DisplayName("TC-68-05: Expired mandatory certification flags candidate and reduces certification score")
        void testExpiredCertification() {
            CandidateEligibilityResponseDto eligibility = CandidateEligibilityResponseDto.builder()
                    .overallStatus(EligibilityStatus.INELIGIBLE)
                    .certificationEvaluation(CertificationEvaluationResultDto.builder()
                            .totalRequired(1)
                            .matchedRequired(0)
                            .expiredCount(1)
                            .build())
                    .build();

            CandidateMatchExplanationResponseDto res = engine.buildMatchExplanation(
                    1L, 10L, "Bob", "Architect", null, eligibility, defaultConfig);

            assertThat(res.isEligible()).isFalse();
            assertThat(res.getEligibilityStatus()).isEqualTo(EligibilityStatus.INELIGIBLE);
            assertThat(res.getUnmetMandatoryReasons()).contains("One or more mandatory certifications are expired.");
            assertThat(res.getDimensionScores().get(MatchScoringDimension.CERTIFICATIONS).getRawScore()).isLessThan(50.0);
        }
    }

    @Nested
    @DisplayName("2. Service & Batch Ranking Verification")
    class ServiceBatchTests {

        @Test
        @DisplayName("TC-68-06: Batch evaluations are ranked by eligibility tier first, then overall score descending")
        void testBatchRankingOrdering() {
            JobSearchProjection job = new JobSearchProjection();
            job.setId(100L);
            job.setTitle("Cloud Architect");
            job.setCompanyName("Hyrr Enterprises");
            when(jobRepository.findById(100L)).thenReturn(Optional.of(job));

            CandidateSearchProjection cand1 = new CandidateSearchProjection();
            cand1.setId(1L);
            cand1.setFullName("Candidate Ineligible (High Score)");
            cand1.setPublicProfile(true);

            CandidateSearchProjection cand2 = new CandidateSearchProjection();
            cand2.setId(2L);
            cand2.setFullName("Candidate Eligible (Lower Score)");
            cand2.setPublicProfile(true);

            when(candidateRepository.findById(1L)).thenReturn(Optional.of(cand1));
            when(candidateRepository.findById(2L)).thenReturn(Optional.of(cand2));

            // Cand 1: 95% skill score but INELIGIBLE (e.g. failed cert)
            when(skillMatchingService.evaluateMatch(any(), any())).thenReturn(
                    SkillMatchResponseDto.builder().coverage(SkillCoverageMetricsDto.builder().totalRequiredSkills(1).matchedRequiredSkills(1).requiredSkillCoverage(100.0).build()).build());

            when(eligibilityService.evaluateCandidateEligibility(any(), any()))
                    .thenReturn(CandidateEligibilityResponseDto.builder().overallStatus(EligibilityStatus.INELIGIBLE).build())
                    .thenReturn(CandidateEligibilityResponseDto.builder().overallStatus(EligibilityStatus.ELIGIBLE).build());

            BatchMatchExplanationRequest batchReq = BatchMatchExplanationRequest.builder()
                    .jobId(100L)
                    .candidateIds(List.of(1L, 2L))
                    .build();

            SearchPrincipal principal = SearchPrincipal.builder().email("recruiter1@hyrr.com").role("RECRUITER").build();
            BatchMatchExplanationResponseDto batchRes = matchExplanationService.evaluateBatchMatchExplanation(batchReq, principal);

            assertThat(batchRes.getEvaluations()).hasSize(2);
            // First candidate in ranked order MUST be the ELIGIBLE candidate (cand2), despite lower technical score
            assertThat(batchRes.getEvaluations().get(0).getCandidateId()).isEqualTo(2L);
            assertThat(batchRes.getEvaluations().get(0).getEligibilityStatus()).isEqualTo(EligibilityStatus.ELIGIBLE);
            assertThat(batchRes.getEvaluations().get(1).getCandidateId()).isEqualTo(1L);
            assertThat(batchRes.getEvaluations().get(1).getEligibilityStatus()).isEqualTo(EligibilityStatus.INELIGIBLE);
        }

        @Test
        @DisplayName("TC-68-07: Candidate comparison builds cross-candidate matrix")
        void testCandidateComparison() {
            JobSearchProjection job = new JobSearchProjection();
            job.setId(200L);
            job.setTitle("Frontend Lead");
            job.setCompanyName("Hyrr Tech");
            when(jobRepository.findById(200L)).thenReturn(Optional.of(job));

            CandidateSearchProjection cand1 = new CandidateSearchProjection();
            cand1.setId(11L);
            cand1.setFullName("Alice");
            cand1.setPublicProfile(true);

            CandidateSearchProjection cand2 = new CandidateSearchProjection();
            cand2.setId(12L);
            cand2.setFullName("Bob");
            cand2.setPublicProfile(true);

            when(candidateRepository.findById(11L)).thenReturn(Optional.of(cand1));
            when(candidateRepository.findById(12L)).thenReturn(Optional.of(cand2));

            when(skillMatchingService.evaluateMatch(any(), any())).thenReturn(
                    SkillMatchResponseDto.builder().coverage(SkillCoverageMetricsDto.builder().totalRequiredSkills(1).matchedRequiredSkills(1).requiredSkillCoverage(100.0).build()).build());
            when(eligibilityService.evaluateCandidateEligibility(any(), any())).thenReturn(
                    CandidateEligibilityResponseDto.builder().overallStatus(EligibilityStatus.ELIGIBLE).build());

            CandidateComparisonRequest compReq = CandidateComparisonRequest.builder()
                    .jobId(200L)
                    .candidateIds(List.of(11L, 12L))
                    .build();

            SearchPrincipal principal = SearchPrincipal.builder().email("recruiter1@hyrr.com").role("RECRUITER").build();
            CandidateComparisonResponseDto compRes = matchExplanationService.compareCandidates(compReq, principal);

            assertThat(compRes.getCandidates()).hasSize(2);
            assertThat(compRes.getComparisonMatrix()).containsKey("Overall Match Score");
            assertThat(compRes.getComparisonMatrix().get("Overall Match Score")).containsKeys(11L, 12L);
            assertThat(compRes.getComparisonSummary()).contains("Compared 2 candidates");
        }

        @Test
        @DisplayName("TC-68-08: Admin configuration update security enforcement")
        void testAdminConfigurationSecurity() {
            SearchPrincipal nonAdmin = SearchPrincipal.builder().email("user1@hyrr.com").role("RECRUITER").build();
            MatchScoringConfigDto newConfig = MatchScoringConfigDto.builder()
                    .requiredSkillsWeight(0.40)
                    .relevantExperienceWeight(0.30)
                    .educationWeight(0.15)
                    .certificationsWeight(0.10)
                    .preferredSkillsWeight(0.05)
                    .build();

            assertThatThrownBy(() -> matchExplanationService.updateScoringConfig(newConfig, nonAdmin))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Only platform administrators");

            SearchPrincipal admin = SearchPrincipal.builder().email("admin1@hyrr.com").role("SUPER_ADMIN").build();
            MatchScoringConfigDto updated = matchExplanationService.updateScoringConfig(newConfig, admin);
            assertThat(updated.getRequiredSkillsWeight()).isEqualTo(0.40);
        }
    }
}
