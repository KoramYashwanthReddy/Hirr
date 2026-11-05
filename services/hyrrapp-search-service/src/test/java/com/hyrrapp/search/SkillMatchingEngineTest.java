package com.hyrrapp.search;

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

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Enterprise Test Suite for Module 66:
 * Recruitment-Specific Skill Matching Engine.
 */
@DisplayName("Module 66: Recruitment-Specific Skill Matching Engine")
class SkillMatchingEngineTest {

    private SkillTaxonomyRegistry taxonomyRegistry;
    private SkillMatchingEngine matchingEngine;
    private JobSearchProjectionRepository jobRepository;
    private CandidateSearchProjectionRepository candidateRepository;
    private DefaultRecruitmentSkillMatchingService skillMatchingService;

    private SearchPrincipal recruiterPrincipal;
    private SearchPrincipal candidatePrincipal;

    @BeforeEach
    void setUp() {
        taxonomyRegistry = new SkillTaxonomyRegistry();
        matchingEngine = new SkillMatchingEngine(taxonomyRegistry);
        jobRepository = mock(JobSearchProjectionRepository.class);
        candidateRepository = mock(CandidateSearchProjectionRepository.class);
        skillMatchingService = new DefaultRecruitmentSkillMatchingService(
                taxonomyRegistry,
                matchingEngine,
                jobRepository,
                candidateRepository
        );

        recruiterPrincipal = SearchPrincipal.builder()
                .id(101L)
                .email("recruiter@techcorp.com")
                .companyId(1000L)
                .role("RECRUITER")
                .enabled(true)
                .build();

        candidatePrincipal = SearchPrincipal.builder()
                .id(201L)
                .email("candidate@example.com")
                .role("CANDIDATE")
                .enabled(true)
                .build();
    }

    // =========================================================================
    // 1. SKILL NORMALIZATION & CANONICAL RESOLUTION
    // =========================================================================
    @Nested
    @DisplayName("1. Skill Normalization & Canonical Resolution")
    class NormalizationTests {

        @Test
        @DisplayName("Resolves standard synonyms to canonical display names")
        void testCanonicalResolution() {
            assertThat(taxonomyRegistry.resolveCanonical("k8s")).contains("Kubernetes");
            assertThat(taxonomyRegistry.resolveCanonical("Core Java")).contains("Java");
            assertThat(taxonomyRegistry.resolveCanonical("springboot")).contains("Spring Boot");
            assertThat(taxonomyRegistry.resolveCanonical("Postgre SQL")).contains("PostgreSQL");
            assertThat(taxonomyRegistry.resolveCanonical("RESTful APIs")).contains("REST API");
            assertThat(taxonomyRegistry.resolveCanonical("js")).contains("JavaScript");
        }

        @Test
        @DisplayName("Preserves critical tech symbols during normalization")
        void testSpecialSymbolsPreserved() {
            assertThat(taxonomyRegistry.normalizeString("  C++  ")).isEqualTo("c++");
            assertThat(taxonomyRegistry.normalizeString("C#")).isEqualTo("c#");
            assertThat(taxonomyRegistry.normalizeString(".NET")).isEqualTo(".net");
            assertThat(taxonomyRegistry.normalizeString("CI/CD")).isEqualTo("ci/cd");
            assertThat(taxonomyRegistry.normalizeString("Node.js")).isEqualTo("node.js");
        }
    }

    // =========================================================================
    // 2. EXPLICIT NEGATIVE MATCHING RULES
    // =========================================================================
    @Nested
    @DisplayName("2. Negative Matching Protection")
    class NegativeMatchTests {

        @Test
        @DisplayName("Prevents false-positive match between Java and JavaScript")
        void testJavaVsJavaScript() {
            assertThat(taxonomyRegistry.isNegativeMatch("Java", "JavaScript")).isTrue();
            assertThat(taxonomyRegistry.isNegativeMatch("JavaScript", "Java")).isTrue();
            assertThat(taxonomyRegistry.isNegativeMatch("Core Java", "JS")).isTrue();
        }

        @Test
        @DisplayName("Prevents false-positive match between PostgreSQL and MySQL")
        void testPostgresVsMysql() {
            assertThat(taxonomyRegistry.isNegativeMatch("PostgreSQL", "MySQL")).isTrue();
            assertThat(taxonomyRegistry.isNegativeMatch("postgres", "my sql")).isTrue();
        }

        @Test
        @DisplayName("Prevents false-positive match between Spring Framework and Spring Boot")
        void testSpringVsSpringBoot() {
            assertThat(taxonomyRegistry.isNegativeMatch("Spring Framework", "Spring Boot")).isTrue();
            assertThat(taxonomyRegistry.isNegativeMatch("spring", "springboot")).isTrue();
        }

        @Test
        @DisplayName("Prevents false-positive match between HTML5 and CSS3")
        void testHtmlVsCss() {
            assertThat(taxonomyRegistry.isNegativeMatch("HTML5", "CSS3")).isTrue();
        }
    }

    // =========================================================================
    // 3. REQUIRED VS PREFERRED SKILL EVALUATION
    // =========================================================================
    @Nested
    @DisplayName("3. Required vs Preferred Evaluation")
    class RequiredVsPreferredTests {

        @Test
        @DisplayName("Disaggregates required and preferred skills accurately")
        void testDisaggregatedMatching() {
            List<JobSkillRequirementInputDto> jobReqs = List.of(
                    JobSkillRequirementInputDto.builder().skillName("Java").requirementType(SkillRequirementType.REQUIRED).build(),
                    JobSkillRequirementInputDto.builder().skillName("Spring Boot").requirementType(SkillRequirementType.REQUIRED).build(),
                    JobSkillRequirementInputDto.builder().skillName("PostgreSQL").requirementType(SkillRequirementType.REQUIRED).build(),
                    JobSkillRequirementInputDto.builder().skillName("Docker").requirementType(SkillRequirementType.PREFERRED).build(),
                    JobSkillRequirementInputDto.builder().skillName("Kafka").requirementType(SkillRequirementType.PREFERRED).build()
            );

            List<CandidateSkillInputDto> candSkills = List.of(
                    CandidateSkillInputDto.builder().skillName("Java Programming").build(),
                    CandidateSkillInputDto.builder().skillName("Spring Boot").build(),
                    CandidateSkillInputDto.builder().skillName("MySQL").build(), // Note: Does NOT match PostgreSQL!
                    CandidateSkillInputDto.builder().skillName("Docker").build()
            );

            SkillMatchResponseDto response = matchingEngine.evaluateMatch(
                    1L, 100L, "Backend Engineer", "Alice",
                    jobReqs, candSkills, 4, 3
            );

            assertThat(response).isNotNull();
            assertThat(response.getMatchedRequiredSkills()).containsExactlyInAnyOrder("Java", "Spring Boot");
            assertThat(response.getMissingRequiredSkills()).containsExactly("PostgreSQL");

            assertThat(response.getMatchedPreferredSkills()).containsExactly("Docker");
            assertThat(response.getMissingPreferredSkills()).containsExactly("Apache Kafka");

            // Additional skills: MySQL was not required/preferred
            assertThat(response.getCandidateAdditionalSkills()).contains("MySQL");

            // Required coverage: 2 / 3 = 66.7%
            assertThat(response.getCoverage().getRequiredSkillCoverage()).isEqualTo(66.7);
            // Preferred coverage: 1 / 2 = 50.0%
            assertThat(response.getCoverage().getPreferredSkillCoverage()).isEqualTo(50.0);
            // Composite: (66.7 * 0.7) + (50.0 * 0.3) = 46.69 + 15.0 = 61.7%
            assertThat(response.getCoverage().getCompositeScore()).isEqualTo(61.7);
        }

        @Test
        @DisplayName("Handles zero required or preferred skills without dividing by zero")
        void testZeroRequirementsSafe() {
            SkillMatchResponseDto response = matchingEngine.evaluateMatch(
                    1L, 100L, "General Role", "Bob",
                    Collections.emptyList(), Collections.emptyList(), 2, 2
            );

            assertThat(response.getCoverage().getRequiredSkillCoverage()).isEqualTo(100.0);
            assertThat(response.getCoverage().getPreferredSkillCoverage()).isEqualTo(100.0);
            assertThat(response.getCoverage().getCompositeScore()).isEqualTo(100.0);
            assertThat(response.getMatches()).isEmpty();
        }
    }

    // =========================================================================
    // 4. PROFICIENCY & EXPERIENCE COMPARISON
    // =========================================================================
    @Nested
    @DisplayName("4. Proficiency & Experience Comparisons")
    class ProficiencyAndExperienceTests {

        @Test
        @DisplayName("Evaluates proficiency meets, exceeds, and below requirements")
        void testProficiencyComparison() {
            List<JobSkillRequirementInputDto> jobReqs = List.of(
                    JobSkillRequirementInputDto.builder().skillName("Java").requirementType(SkillRequirementType.REQUIRED)
                            .minimumProficiency("INTERMEDIATE").build(),
                    JobSkillRequirementInputDto.builder().skillName("Spring Boot").requirementType(SkillRequirementType.REQUIRED)
                            .minimumProficiency("EXPERT").build()
            );

            List<CandidateSkillInputDto> candSkills = List.of(
                    CandidateSkillInputDto.builder().skillName("Java").proficiencyLevel("ADVANCED").build(),
                    CandidateSkillInputDto.builder().skillName("Spring Boot").proficiencyLevel("INTERMEDIATE").build()
            );

            SkillMatchResponseDto response = matchingEngine.evaluateMatch(
                    1L, 100L, "Senior Dev", "Carol",
                    jobReqs, candSkills, 5, 4
            );

            SkillMatchItemDto javaItem = response.getMatches().stream()
                    .filter(m -> m.getJobSkill().equals("Java"))
                    .findFirst().orElseThrow();
            assertThat(javaItem.getProficiencyComparison()).isEqualTo(ProficiencyComparison.EXCEEDS_REQUIREMENT);

            SkillMatchItemDto springItem = response.getMatches().stream()
                    .filter(m -> m.getJobSkill().equals("Spring Boot"))
                    .findFirst().orElseThrow();
            assertThat(springItem.getProficiencyComparison()).isEqualTo(ProficiencyComparison.BELOW_REQUIREMENT);
        }

        @Test
        @DisplayName("Evaluates experience meets, exceeds, and below expectations")
        void testExperienceComparison() {
            List<JobSkillRequirementInputDto> jobReqs = List.of(
                    JobSkillRequirementInputDto.builder().skillName("Python").requirementType(SkillRequirementType.REQUIRED)
                            .minimumYearsExperience(3.0).build()
            );

            List<CandidateSkillInputDto> candSkills = List.of(
                    CandidateSkillInputDto.builder().skillName("Python").yearsOfExperience(5.0).build()
            );

            SkillMatchResponseDto response = matchingEngine.evaluateMatch(
                    1L, 100L, "Data Engineer", "Dave",
                    jobReqs, candSkills, 5, 3
            );

            SkillMatchItemDto pythonItem = response.getMatches().get(0);
            assertThat(pythonItem.getExperienceComparison()).isEqualTo(ExperienceComparison.EXCEEDS_REQUIREMENT);
        }
    }

    // =========================================================================
    // 5. TRACEABLE EVIDENCE & EXPLANATIONS
    // =========================================================================
    @Nested
    @DisplayName("5. Traceable Match Explanations")
    class EvidenceExplanationTests {

        @Test
        @DisplayName("Generates human-readable evidence strings with canonical synonym details")
        void testExplanationGeneration() {
            List<JobSkillRequirementInputDto> jobReqs = List.of(
                    JobSkillRequirementInputDto.builder().skillName("PostgreSQL").requirementType(SkillRequirementType.REQUIRED).build()
            );
            List<CandidateSkillInputDto> candSkills = List.of(
                    CandidateSkillInputDto.builder().skillName("psql").build()
            );

            SkillMatchResponseDto response = matchingEngine.evaluateMatch(
                    1L, 100L, "DBA", "Eve",
                    jobReqs, candSkills, null, null
            );

            SkillMatchItemDto item = response.getMatches().get(0);
            assertThat(item.getMatchStatus()).isEqualTo(SkillMatchStatus.MATCHED);
            assertThat(item.getMatchingMethod()).isEqualTo(SkillMatchMethod.CONFIGURED_SYNONYM);
            assertThat(item.getExplanation()).contains("canonical synonym mapping to 'PostgreSQL' from candidate skill 'psql'");
        }
    }

    // =========================================================================
    // 6. PERSISTENCE REPOSITORY & SERVICE INTEGRATION
    // =========================================================================
    @Nested
    @DisplayName("6. Repository & Service Integration")
    class ServiceIntegrationTests {

        @Test
        @DisplayName("Loads job and candidate projections and calculates match")
        void testEvaluateMatchWithProjections() {
            JobSearchProjection mockJob = JobSearchProjection.builder()
                    .id(10L)
                    .title("Senior Java Developer")
                    .companyName("TechCorp")
                    .companyId(1000L)
                    .skills("Java, Spring Boot, PostgreSQL, Docker, Kubernetes")
                    .status("ACTIVE")
                    .build();

            CandidateSearchProjection mockCand = CandidateSearchProjection.builder()
                    .id(50L)
                    .userId(50L)
                    .fullName("John Doe")
                    .skills("Java, Spring Boot, Docker")
                    .experienceYears(4)
                    .publicProfile(true)
                    .build();

            when(jobRepository.findById(10L)).thenReturn(Optional.of(mockJob));
            when(candidateRepository.findById(50L)).thenReturn(Optional.of(mockCand));

            SkillMatchRequest request = SkillMatchRequest.builder()
                    .jobId(10L)
                    .candidateId(50L)
                    .build();

            SkillMatchResponseDto response = skillMatchingService.evaluateMatch(request, recruiterPrincipal);

            assertThat(response).isNotNull();
            assertThat(response.getJobId()).isEqualTo(10L);
            assertThat(response.getCandidateId()).isEqualTo(50L);
            assertThat(response.getMatchedRequiredSkills()).contains("Java", "Spring Boot");
        }

        @Test
        @DisplayName("Rejects access to private candidate profile by unauthorized candidate principal")
        void testPrivateCandidateProfileAccessDenied() {
            CandidateSearchProjection privateCand = CandidateSearchProjection.builder()
                    .id(99L)
                    .userId(99L)
                    .fullName("Secret Candidate")
                    .publicProfile(false) // Private!
                    .build();

            when(candidateRepository.findById(99L)).thenReturn(Optional.of(privateCand));

            SkillMatchRequest request = SkillMatchRequest.builder()
                    .candidateId(99L)
                    .build();

            // CandidatePrincipal has ID 201L != 99L
            assertThatThrownBy(() -> skillMatchingService.evaluateMatch(request, candidatePrincipal))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Private candidate profile requires recruiter or admin privileges");
        }

        @Test
        @DisplayName("Evaluates batch candidate matches ranked by composite score")
        void testBatchSkillMatchRanking() {
            JobSearchProjection mockJob = JobSearchProjection.builder()
                    .id(20L)
                    .title("Cloud Architect")
                    .companyName("CloudCo")
                    .companyId(1000L)
                    .skills("AWS, Kubernetes, Terraform, Docker")
                    .status("ACTIVE")
                    .build();

            CandidateSearchProjection candA = CandidateSearchProjection.builder()
                    .id(1L).fullName("Cand A").skills("AWS, Docker").publicProfile(true).build();

            CandidateSearchProjection candB = CandidateSearchProjection.builder()
                    .id(2L).fullName("Cand B").skills("AWS, Kubernetes, Terraform, Docker").publicProfile(true).build();

            when(jobRepository.findById(20L)).thenReturn(Optional.of(mockJob));
            when(candidateRepository.findById(1L)).thenReturn(Optional.of(candA));
            when(candidateRepository.findById(2L)).thenReturn(Optional.of(candB));

            BatchSkillMatchRequest request = BatchSkillMatchRequest.builder()
                    .jobId(20L)
                    .candidateIds(List.of(1L, 2L))
                    .build();

            BatchSkillMatchResponseDto batchRes = skillMatchingService.evaluateBatch(request, recruiterPrincipal);

            assertThat(batchRes).isNotNull();
            assertThat(batchRes.getCandidateCount()).isEqualTo(2);
            // Cand B has 100% match, Cand A has 50% match -> Cand B must be first!
            assertThat(batchRes.getRankedCandidates().get(0).getCandidateName()).isEqualTo("Cand B");
            assertThat(batchRes.getRankedCandidates().get(0).getCoverage().getCompositeScore()).isGreaterThan(
                    batchRes.getRankedCandidates().get(1).getCoverage().getCompositeScore()
            );
        }
    }
}
