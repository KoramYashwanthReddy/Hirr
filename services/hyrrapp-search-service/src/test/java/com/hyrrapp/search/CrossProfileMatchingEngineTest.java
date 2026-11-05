package com.hyrrapp.search;

import com.hyrrapp.search.crossprofile.*;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.skillmatching.JobSkillRequirementInputDto;
import com.hyrrapp.search.skillmatching.SkillRequirementType;
import com.hyrrapp.search.skillmatching.SkillTaxonomyRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise-grade automated test suite for HUSP Module 69:
 * Cross-Profile Skill and Competency Matching.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 69: Cross-Profile Skill and Competency Matching")
class CrossProfileMatchingEngineTest {

    private SkillTaxonomyRegistry skillTaxonomyRegistry;
    private CompetencyTaxonomyRegistry competencyRegistry;
    private CrossProfileMatchingEngine matchingEngine;

    @Mock
    private CandidateSearchProjectionRepository candidateRepository;

    @Mock
    private JobSearchProjectionRepository jobRepository;

    private DefaultCrossProfileMatchingService matchingService;

    @BeforeEach
    void setUp() {
        skillTaxonomyRegistry = new SkillTaxonomyRegistry();
        competencyRegistry = new CompetencyTaxonomyRegistry(skillTaxonomyRegistry);
        competencyRegistry.initCompetencies();

        matchingEngine = new CrossProfileMatchingEngine(skillTaxonomyRegistry, competencyRegistry);
        matchingService = new DefaultCrossProfileMatchingService(
                matchingEngine,
                competencyRegistry,
                candidateRepository,
                jobRepository
        );
    }

    @Nested
    @DisplayName("1. Cross-Profile Skill Overlap & Uniqueness")
    class SkillOverlapTests {

        @Test
        @DisplayName("Identifies skills shared across all candidates vs unique skills")
        void testSharedAndUniqueSkills() {
            ProfileSkillSummaryDto candA = ProfileSkillSummaryDto.builder()
                    .candidateId(101L)
                    .candidateName("Alice")
                    .rawSkills(List.of("Java", "Spring Boot", "PostgreSQL", "Docker"))
                    .build();

            ProfileSkillSummaryDto candB = ProfileSkillSummaryDto.builder()
                    .candidateId(102L)
                    .candidateName("Bob")
                    .rawSkills(List.of("Core Java", "Spring Boot", "Redis", "Kubernetes"))
                    .build();

            ProfileSkillSummaryDto candC = ProfileSkillSummaryDto.builder()
                    .candidateId(103L)
                    .candidateName("Charlie")
                    .rawSkills(List.of("Java SE", "Spring-Boot", "PostgreSQL", "React"))
                    .build();

            CrossProfileComparisonResponseDto response = matchingEngine.compareProfiles(
                    List.of(candA, candB, candC),
                    Collections.emptyList()
            );

            assertNotNull(response);
            assertEquals(3, response.getCandidateCount());

            // Core Java, Java SE, and Java all resolve to canonical "Java"
            assertTrue(response.getSharedAllSkills().contains("Java"));
            // Spring Boot, Spring-Boot both resolve to "Spring Boot"
            assertTrue(response.getSharedAllSkills().contains("Spring Boot"));

            // PostgreSQL is shared by Alice and Charlie (subset: 2 of 3)
            assertTrue(response.getSharedSubsetSkills().contains("PostgreSQL"));

            // Unique skills
            Map<Long, List<String>> uniqueMap = response.getUniqueSkillsByCandidate();
            assertTrue(uniqueMap.get(101L).contains("Docker"));
            assertTrue(uniqueMap.get(102L).contains("Redis"));
            assertTrue(uniqueMap.get(102L).contains("Kubernetes"));
            assertTrue(uniqueMap.get(103L).contains("React"));

            assertTrue(response.getSharedSkillCoveragePercent() > 0.0);
            assertNotNull(response.getComparisonSummary());
        }

        @Test
        @DisplayName("Safely isolates negative match false positives (Java vs JavaScript)")
        void testNegativeMatchingProtection() {
            ProfileSkillSummaryDto candJava = ProfileSkillSummaryDto.builder()
                    .candidateId(201L)
                    .candidateName("Java Dev")
                    .rawSkills(List.of("Java"))
                    .build();

            ProfileSkillSummaryDto candJs = ProfileSkillSummaryDto.builder()
                    .candidateId(202L)
                    .candidateName("JS Dev")
                    .rawSkills(List.of("JavaScript"))
                    .build();

            CrossProfileComparisonResponseDto response = matchingEngine.compareProfiles(
                    List.of(candJava, candJs),
                    Collections.emptyList()
            );

            // Java and JavaScript must NOT be merged or treated as shared
            assertEquals(0, response.getSharedAllSkills().size());
            assertEquals(0, response.getSharedSubsetSkills().size());
            assertEquals(List.of("Java"), response.getUniqueSkillsByCandidate().get(201L));
            assertEquals(List.of("JavaScript"), response.getUniqueSkillsByCandidate().get(202L));
        }
    }

    @Nested
    @DisplayName("2. Complementary Capabilities & Competency Coverage")
    class CompetencyTests {

        @Test
        @DisplayName("Detects complementary competencies across specialized candidates")
        void testComplementaryCapabilities() {
            ProfileSkillSummaryDto backendDev = ProfileSkillSummaryDto.builder()
                    .candidateId(301L)
                    .candidateName("Backend Specialist")
                    .rawSkills(List.of("Java", "Spring Boot", "PostgreSQL"))
                    .build();

            ProfileSkillSummaryDto frontendDev = ProfileSkillSummaryDto.builder()
                    .candidateId(302L)
                    .candidateName("Frontend Specialist")
                    .rawSkills(List.of("React", "TypeScript", "CSS3"))
                    .build();

            CrossProfileComparisonResponseDto response = matchingEngine.compareProfiles(
                    List.of(backendDev, frontendDev),
                    Collections.emptyList()
            );

            assertNotNull(response);
            assertFalse(response.getComplementarySkills().isEmpty(),
                    "Complementary skills should be identified across Backend and Frontend domains");

            // Verify competency coverage
            List<CompetencyCoverageDto> coverage = response.getCompetencyCoverage();
            boolean backendCovered = coverage.stream()
                    .anyMatch(c -> c.getCompetencyId().equals("COMP_BACKEND_ENG") && c.isSatisfied());
            boolean frontendCovered = coverage.stream()
                    .anyMatch(c -> c.getCompetencyId().equals("COMP_FRONTEND_ENG") && c.isSatisfied());

            assertTrue(backendCovered, "Backend competency should be satisfied by candidate 301");
            assertTrue(frontendCovered, "Frontend competency should be satisfied by candidate 302");
            assertTrue(response.getCompetencyCoveragePercent() > 0.0);
        }

        @Test
        @DisplayName("Returns full competency framework taxonomy")
        void testCompetencyFrameworkTaxonomy() {
            List<CompetencyDefinitionDto> framework = matchingService.getCompetencyFramework();
            assertNotNull(framework);
            assertFalse(framework.isEmpty());
            assertTrue(framework.stream().anyMatch(c -> c.getCompetencyId().equals("COMP_PROG_LANG")));
            assertTrue(framework.stream().anyMatch(c -> c.getCompetencyId().equals("COMP_DATA_ARCH")));
        }
    }

    @Nested
    @DisplayName("3. Multi-Candidate Job Requirement Comparison")
    class JobComparisonTests {

        @Test
        @DisplayName("Identifies shared job skills, individual strengths, and common gaps")
        void testJobRequirementComparison() {
            ProfileSkillSummaryDto candA = ProfileSkillSummaryDto.builder()
                    .candidateId(401L)
                    .candidateName("Dev A")
                    .rawSkills(List.of("Java", "Spring Boot", "PostgreSQL", "Docker"))
                    .build();

            ProfileSkillSummaryDto candB = ProfileSkillSummaryDto.builder()
                    .candidateId(402L)
                    .candidateName("Dev B")
                    .rawSkills(List.of("Java", "Spring Boot", "AWS"))
                    .build();

            List<JobSkillRequirementInputDto> jobReqs = List.of(
                    JobSkillRequirementInputDto.builder().skillName("Java").requirementType(SkillRequirementType.REQUIRED).build(),
                    JobSkillRequirementInputDto.builder().skillName("Spring Boot").requirementType(SkillRequirementType.REQUIRED).build(),
                    JobSkillRequirementInputDto.builder().skillName("Kubernetes").requirementType(SkillRequirementType.REQUIRED).build(),
                    JobSkillRequirementInputDto.builder().skillName("PostgreSQL").requirementType(SkillRequirementType.PREFERRED).build()
            );

            CandidateJobComparisonResponseDto response = matchingEngine.compareAgainstJob(
                    999L,
                    "Senior Backend Engineer",
                    "Acme Corp",
                    jobReqs,
                    List.of(candA, candB)
            );

            assertNotNull(response);
            assertEquals(999L, response.getJobId());

            // Java and Spring Boot are shared by both candidates
            assertTrue(response.getSharedJobSkills().contains("Java"));
            assertTrue(response.getSharedJobSkills().contains("Spring Boot"));

            // PostgreSQL is an individual strength of Dev A
            assertTrue(response.getCandidateStrengths().get(401L).contains("PostgreSQL"));

            // Kubernetes is missing across all candidates -> common gap
            assertTrue(response.getCommonGaps().contains("Kubernetes"));
            assertNotNull(response.getComparisonSummary());
        }
    }

    @Nested
    @DisplayName("4. Security, Tenant Boundaries, and Limits")
    class SecurityAndLimitsTests {

        @Test
        @DisplayName("Enforces minimum cohort bound of 2 candidates")
        void testMinimumCohortBound() {
            CrossProfileComparisonRequest req = CrossProfileComparisonRequest.builder()
                    .candidateIds(List.of(101L))
                    .build();

            SearchPrincipal principal = SearchPrincipal.of(1L, "recruiter@acme.com", "RECRUITER", 55L);

            assertThrows(IllegalArgumentException.class, () ->
                    matchingService.compareProfiles(req, principal));
        }

        @Test
        @DisplayName("Enforces maximum cohort bound of 10 candidates")
        void testMaximumCohortBound() {
            List<Long> elevenIds = List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L);
            CrossProfileComparisonRequest req = CrossProfileComparisonRequest.builder()
                    .candidateIds(elevenIds)
                    .build();

            SearchPrincipal principal = SearchPrincipal.of(1L, "recruiter@acme.com", "RECRUITER", 55L);

            assertThrows(IllegalArgumentException.class, () ->
                    matchingService.compareProfiles(req, principal));
        }

        @Test
        @DisplayName("Prevents cross-tenant job requirement comparison")
        void testCrossTenantJobAccessDenied() {
            JobSearchProjection crossTenantJob = JobSearchProjection.builder()
                    .id(888L)
                    .title("Lead Architect")
                    .companyName("External Corp")
                    .companyId(999L) // Tenant 999
                    .skills("Java, Spring Boot")
                    .build();

            when(jobRepository.findById(888L)).thenReturn(Optional.of(crossTenantJob));

            // Principal belongs to Tenant 55
            SearchPrincipal principal = SearchPrincipal.of(1L, "recruiter@acme.com", "RECRUITER", 55L);

            CandidateJobComparisonRequest req = CandidateJobComparisonRequest.builder()
                    .jobId(888L)
                    .candidateIds(List.of(101L, 102L))
                    .build();

            assertThrows(SecurityException.class, () ->
                    matchingService.compareAgainstJob(req, principal));
        }
    }
}

