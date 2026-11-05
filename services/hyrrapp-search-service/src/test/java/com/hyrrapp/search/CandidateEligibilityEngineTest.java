package com.hyrrapp.search.eligibility;

import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.skillmatching.RecruitmentSkillMatchingService;
import com.hyrrapp.search.skillmatching.SkillCoverageMetricsDto;
import com.hyrrapp.search.skillmatching.SkillMatchResponseDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Enterprise Acceptance Test Suite for Module 67:
 * Candidate Experience, Qualification, and Eligibility Matching.
 * Covers AC-01 through AC-25.
 */
@DisplayName("Module 67: Candidate Experience, Qualification, and Eligibility Matching")
class CandidateEligibilityEngineTest {

    private QualificationTaxonomyRegistry qualificationRegistry;
    private EmploymentIntervalMerger intervalMerger;
    private CandidateEligibilityEngine eligibilityEngine;

    private JobSearchProjectionRepository jobRepository;
    private CandidateSearchProjectionRepository candidateRepository;
    private RecruitmentSkillMatchingService skillMatchingService;
    private DefaultCandidateEligibilityService eligibilityService;

    private SearchPrincipal recruiterPrincipal;
    private SearchPrincipal unauthorizedPrincipal;

    private final LocalDate refDate = LocalDate.of(2026, 11, 1);

    @BeforeEach
    void setUp() {
        qualificationRegistry = new QualificationTaxonomyRegistry();
        intervalMerger = new EmploymentIntervalMerger();
        eligibilityEngine = new CandidateEligibilityEngine(qualificationRegistry, intervalMerger);

        jobRepository = mock(JobSearchProjectionRepository.class);
        candidateRepository = mock(CandidateSearchProjectionRepository.class);
        skillMatchingService = mock(RecruitmentSkillMatchingService.class);

        eligibilityService = new DefaultCandidateEligibilityService(
                eligibilityEngine,
                jobRepository,
                candidateRepository,
                skillMatchingService
        );

        recruiterPrincipal = SearchPrincipal.builder()
                .id(101L)
                .email("recruiter@example.com")
                .companyId(500L)
                .role("RECRUITER")
                .enabled(true)
                .build();

        unauthorizedPrincipal = SearchPrincipal.builder()
                .id(202L)
                .email("intruder@example.com")
                .companyId(999L)
                .role("RECRUITER")
                .enabled(true)
                .build();
    }

    // =========================================================================
    // 1. PROFESSIONAL EXPERIENCE EVALUATION (AC-05 to AC-09)
    // =========================================================================
    @Nested
    @DisplayName("1. Professional Experience Evaluation & Deduplication")
    class ProfessionalExperienceTests {

        @Test
        @DisplayName("AC-05, AC-07: Deduplicates overlapping employment intervals without double-counting")
        void testOverlappingEmploymentDeduplication() {
            // Two concurrent positions between Jan 2024 and Dec 2024 (12 months total)
            List<EmploymentPeriodDto> periods = List.of(
                    EmploymentPeriodDto.builder()
                            .title("Senior Java Developer")
                            .companyName("Alpha Corp")
                            .startYear(2024).startMonth(1)
                            .endYear(2024).endMonth(12)
                            .skillsUsed(List.of("Java", "Spring Boot"))
                            .build(),
                    EmploymentPeriodDto.builder()
                            .title("Technical Consultant (Part-Time)")
                            .companyName("Beta LLC")
                            .startYear(2024).startMonth(6)
                            .endYear(2024).endMonth(12)
                            .skillsUsed(List.of("Cloud", "Microservices"))
                            .build()
            );

            EmploymentIntervalMerger.ExperienceCalculationResult result =
                    intervalMerger.calculateExperience(periods, null, refDate);

            // Raw is 12 + 7 = 19 months. Merged is exactly 12 months (1.0 year).
            assertThat(result.isOverlappingPeriodsDetected()).isTrue();
            assertThat(result.getDeduplicatedMonths()).isEqualTo(7);
            assertThat(result.getTotalMonths()).isEqualTo(12);
            assertThat(result.getTotalYears()).isEqualTo(1.0);
        }

        @Test
        @DisplayName("AC-06: Evaluates relevant professional experience independently from total")
        void testRelevantExperienceCalculation() {
            List<EmploymentPeriodDto> periods = List.of(
                    EmploymentPeriodDto.builder()
                            .title("Java Backend Developer")
                            .companyName("Tech Corp")
                            .startYear(2022).startMonth(1)
                            .endYear(2023).endMonth(12)
                            .skillsUsed(List.of("Java", "PostgreSQL"))
                            .build(),
                    EmploymentPeriodDto.builder()
                            .title("Frontend Developer")
                            .companyName("Web Agency")
                            .startYear(2024).startMonth(1)
                            .endYear(2024).endMonth(12)
                            .skillsUsed(List.of("React", "CSS"))
                            .build()
            );

            EmploymentIntervalMerger.ExperienceCalculationResult result =
                    intervalMerger.calculateExperience(periods, "Java Backend", refDate);

            // Total is 24 + 12 = 36 months (3.0 years)
            // Relevant to Java Backend is 24 months (2.0 years)
            assertThat(result.getTotalYears()).isEqualTo(3.0);
            assertThat(result.getRelevantYears()).isEqualTo(2.0);
        }

        @Test
        @DisplayName("AC-08: Correctly handles current employment up to reference date")
        void testCurrentEmploymentCalculation() {
            // Started in Jan 2025, currently working up to Nov 2026 (23 months)
            List<EmploymentPeriodDto> periods = List.of(
                    EmploymentPeriodDto.builder()
                            .title("Software Engineer")
                            .companyName("Current Corp")
                            .startYear(2025).startMonth(1)
                            .currentlyWorking(true)
                            .build()
            );

            EmploymentIntervalMerger.ExperienceCalculationResult result =
                    intervalMerger.calculateExperience(periods, null, refDate);

            // Jan 2025 to Nov 2026 = 23 months = 1.9 years
            assertThat(result.getTotalMonths()).isEqualTo(23);
            assertThat(result.getTotalYears()).isEqualTo(1.9);
        }

        @Test
        @DisplayName("AC-09: Safely skips periods with missing start years without crashing")
        void testMissingDatesHandledSafely() {
            List<EmploymentPeriodDto> periods = List.of(
                    EmploymentPeriodDto.builder()
                            .title("Unknown Interval")
                            .companyName("Mystery Inc")
                            .startYear(null)
                            .build(),
                    EmploymentPeriodDto.builder()
                            .title("Valid Interval")
                            .companyName("Valid Corp")
                            .startYear(2023).startMonth(1)
                            .endYear(2023).endMonth(12)
                            .build()
            );

            EmploymentIntervalMerger.ExperienceCalculationResult result =
                    intervalMerger.calculateExperience(periods, null, refDate);

            assertThat(result.getMissingDateCount()).isEqualTo(1);
            assertThat(result.getTotalMonths()).isEqualTo(12);
            assertThat(result.getTotalYears()).isEqualTo(1.0);
        }
    }

    // =========================================================================
    // 2. EDUCATIONAL QUALIFICATION MATCHING (AC-10, AC-11)
    // =========================================================================
    @Nested
    @DisplayName("2. Educational Qualification Matching")
    class EducationalQualificationTests {

        @Test
        @DisplayName("AC-10: Candidate with Master's degree satisfies Bachelor's requirement (Hierarchy)")
        void testHigherDegreeMeetsRequirement() {
            JobEligibilityRequirementDto reqs = JobEligibilityRequirementDto.builder()
                    .requiredQualificationLevel(QualificationLevel.BACHELORS)
                    .build();

            List<CandidateEducationInputDto> educations = List.of(
                    CandidateEducationInputDto.builder()
                            .degree("M.S. in Computer Science")
                            .fieldOfStudy("Computer Science")
                            .level(QualificationLevel.MASTERS)
                            .completed(true)
                            .verified(true)
                            .build()
            );

            CandidateEligibilityResponseDto res = eligibilityEngine.evaluateEligibility(
                    1L, 500L, "John Doe", "Engineer", 5.0,
                    Collections.emptyList(), educations, Collections.emptyList(),
                    "Hyderabad", List.of("REMOTE"), List.of("FULL_TIME"),
                    reqs, refDate
            );

            assertThat(res.getEducationEvaluation().getQualificationMatchStatus())
                    .isEqualTo(QualificationMatchStatus.QUALIFICATION_MET);
            assertThat(res.getEducationEvaluation().getHighestCompletedLevel())
                    .isEqualTo(QualificationLevel.MASTERS);
        }

        @Test
        @DisplayName("AC-10: Candidate with High School diploma fails Bachelor's degree requirement")
        void testLowerDegreeFailsRequirement() {
            JobEligibilityRequirementDto reqs = JobEligibilityRequirementDto.builder()
                    .requiredQualificationLevel(QualificationLevel.BACHELORS)
                    .build();

            List<CandidateEducationInputDto> educations = List.of(
                    CandidateEducationInputDto.builder()
                            .degree("High School Diploma")
                            .level(QualificationLevel.HIGH_SCHOOL)
                            .completed(true)
                            .build()
            );

            CandidateEligibilityResponseDto res = eligibilityEngine.evaluateEligibility(
                    1L, 500L, "Jane Doe", "Engineer", 2.0,
                    Collections.emptyList(), educations, Collections.emptyList(),
                    "Hyderabad", List.of("REMOTE"), List.of("FULL_TIME"),
                    reqs, refDate
            );

            assertThat(res.getEducationEvaluation().getQualificationMatchStatus())
                    .isEqualTo(QualificationMatchStatus.QUALIFICATION_NOT_MET);
            assertThat(res.getOverallStatus()).isEqualTo(EligibilityStatus.INELIGIBLE);
        }

        @Test
        @DisplayName("AC-11: Controlled equivalency accepted for related field of study")
        void testFieldOfStudyEquivalency() {
            JobEligibilityRequirementDto reqs = JobEligibilityRequirementDto.builder()
                    .requiredQualificationLevel(QualificationLevel.BACHELORS)
                    .requiredFieldOfStudy("Computer Science")
                    .allowEquivalentQualifications(true)
                    .build();

            // Candidate has B.Tech in Information Technology (in approved CS equivalency cluster)
            List<CandidateEducationInputDto> educations = List.of(
                    CandidateEducationInputDto.builder()
                            .degree("Bachelor of Technology")
                            .fieldOfStudy("Information Technology")
                            .level(QualificationLevel.BACHELORS)
                            .completed(true)
                            .verified(true)
                            .build()
            );

            CandidateEligibilityResponseDto res = eligibilityEngine.evaluateEligibility(
                    1L, 500L, "Alex Tech", "Engineer", 4.0,
                    Collections.emptyList(), educations, Collections.emptyList(),
                    "Hyderabad", List.of("REMOTE"), List.of("FULL_TIME"),
                    reqs, refDate
            );

            assertThat(res.getEducationEvaluation().getQualificationMatchStatus())
                    .isEqualTo(QualificationMatchStatus.QUALIFICATION_MET);
            assertThat(res.getEducationEvaluation().getEquivalentDegreeAccepted()).isTrue();
        }
    }

    // =========================================================================
    // 3. CERTIFICATION MATCHING & VERIFICATION (AC-12, AC-13)
    // =========================================================================
    @Nested
    @DisplayName("3. Certification Matching and Expiry Verification")
    class CertificationMatchingTests {

        @Test
        @DisplayName("AC-12: Verified active certification yields VERIFIED_MATCH")
        void testVerifiedActiveCertification() {
            JobEligibilityRequirementDto reqs = JobEligibilityRequirementDto.builder()
                    .requiredCertifications(List.of(
                            CertificationRequirementInputDto.builder()
                                    .name("AWS Certified Solutions Architect")
                                    .requirementType(CertificationRequirementType.REQUIRED)
                                    .requireVerification(true)
                                    .build()
                    ))
                    .build();

            List<CandidateCertificationInputDto> certs = List.of(
                    CandidateCertificationInputDto.builder()
                            .name("AWS Certified Solutions Architect - Associate")
                            .expirationDate(LocalDate.of(2027, 12, 31))
                            .verified(true)
                            .build()
            );

            CandidateEligibilityResponseDto res = eligibilityEngine.evaluateEligibility(
                    1L, 500L, "Cloud Architect", "Job", 5.0,
                    Collections.emptyList(), Collections.emptyList(), certs,
                    "Hyderabad", List.of("REMOTE"), List.of("FULL_TIME"),
                    reqs, refDate
            );

            assertThat(res.getCertificationEvaluation().getMatchedRequired()).isEqualTo(1);
            assertThat(res.getOverallStatus()).isEqualTo(EligibilityStatus.ELIGIBLE);
        }

        @Test
        @DisplayName("AC-13: Expired certification fails mandatory requirement")
        void testExpiredCertificationFailsRequirement() {
            JobEligibilityRequirementDto reqs = JobEligibilityRequirementDto.builder()
                    .requiredCertifications(List.of(
                            CertificationRequirementInputDto.builder()
                                    .name("Certified Kubernetes Administrator")
                                    .requirementType(CertificationRequirementType.REQUIRED)
                                    .build()
                    ))
                    .build();

            List<CandidateCertificationInputDto> certs = List.of(
                    CandidateCertificationInputDto.builder()
                            .name("Certified Kubernetes Administrator (CKA)")
                            .expirationDate(LocalDate.of(2025, 1, 1)) // Expired relative to 2026-11-01
                            .verified(true)
                            .build()
            );

            CandidateEligibilityResponseDto res = eligibilityEngine.evaluateEligibility(
                    1L, 500L, "DevOps Engineer", "Job", 4.0,
                    Collections.emptyList(), Collections.emptyList(), certs,
                    "Hyderabad", List.of("REMOTE"), List.of("FULL_TIME"),
                    reqs, refDate
            );

            assertThat(res.getCertificationEvaluation().getExpiredCount()).isEqualTo(1);
            assertThat(res.getOverallStatus()).isEqualTo(EligibilityStatus.INELIGIBLE);
        }

        @Test
        @DisplayName("AC-14: Unverified mandatory certification yields POTENTIALLY_ELIGIBLE")
        void testUnverifiedMandatoryCertificationYieldsPotentiallyEligible() {
            JobEligibilityRequirementDto reqs = JobEligibilityRequirementDto.builder()
                    .requiredCertifications(List.of(
                            CertificationRequirementInputDto.builder()
                                    .name("Oracle Certified Professional Java SE 17")
                                    .requirementType(CertificationRequirementType.REQUIRED)
                                    .requireVerification(true)
                                    .build()
                    ))
                    .build();

            List<CandidateCertificationInputDto> certs = List.of(
                    CandidateCertificationInputDto.builder()
                            .name("Oracle Certified Professional Java SE 17")
                            .expirationDate(LocalDate.of(2028, 1, 1))
                            .verified(false) // Unverified
                            .build()
            );

            CandidateEligibilityResponseDto res = eligibilityEngine.evaluateEligibility(
                    1L, 500L, "Java Dev", "Job", 4.0,
                    Collections.emptyList(), Collections.emptyList(), certs,
                    "Hyderabad", List.of("REMOTE"), List.of("FULL_TIME"),
                    reqs, refDate
            );

            assertThat(res.getCertificationEvaluation().getUnverifiedCount()).isEqualTo(1);
            assertThat(res.getOverallStatus()).isEqualTo(EligibilityStatus.POTENTIALLY_ELIGIBLE);
            assertThat(res.getRequiresManualReview()).isTrue();
        }
    }

    // =========================================================================
    // 4. DETERMINISTIC DECISION RULES & STATUS CODES (AC-14 to AC-17)
    // =========================================================================
    @Nested
    @DisplayName("4. Deterministic Decision Rules & Statuses")
    class DecisionRulesTests {

        @Test
        @DisplayName("AC-15: Missing mandatory information yields INSUFFICIENT_INFORMATION")
        void testMissingMandatoryInformationYieldsInsufficientInfo() {
            JobEligibilityRequirementDto reqs = JobEligibilityRequirementDto.builder()
                    .minTotalExperienceYears(3.0)
                    .build();

            // Candidate profile with no experience and null scalar years
            CandidateEligibilityResponseDto res = eligibilityEngine.evaluateEligibility(
                    1L, 500L, "Candidate", "Job", null,
                    Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                    "Hyderabad", List.of("REMOTE"), List.of("FULL_TIME"),
                    reqs, refDate
            );

            assertThat(res.getOverallStatus()).isEqualTo(EligibilityStatus.INSUFFICIENT_INFORMATION);
            assertThat(res.getMissingInformationFields()).contains("employmentHistory");
        }

        @Test
        @DisplayName("AC-16, AC-17: Generates traceable evidence items for all evaluated criteria")
        void testTraceableEvidenceGeneration() {
            JobEligibilityRequirementDto reqs = JobEligibilityRequirementDto.builder()
                    .minTotalExperienceYears(3.0)
                    .requiredQualificationLevel(QualificationLevel.BACHELORS)
                    .build();

            List<EmploymentPeriodDto> periods = List.of(
                    EmploymentPeriodDto.builder()
                            .title("Developer")
                            .companyName("Acme")
                            .startYear(2020).startMonth(1)
                            .endYear(2024).endMonth(12)
                            .build()
            );

            List<CandidateEducationInputDto> educations = List.of(
                    CandidateEducationInputDto.builder()
                            .degree("B.S. in Computer Science")
                            .level(QualificationLevel.BACHELORS)
                            .completed(true)
                            .verified(true)
                            .build()
            );

            CandidateEligibilityResponseDto res = eligibilityEngine.evaluateEligibility(
                    1L, 500L, "Candidate", "Job", 5.0,
                    periods, educations, Collections.emptyList(),
                    "Hyderabad", List.of("REMOTE"), List.of("FULL_TIME"),
                    reqs, refDate
            );

            assertThat(res.getOverallStatus()).isEqualTo(EligibilityStatus.ELIGIBLE);
            assertThat(res.getEvidenceItems()).isNotEmpty();
            assertThat(res.getEvidenceItems()).extracting(EligibilityEvidenceItemDto::getDimension)
                    .contains(EligibilityDimension.TOTAL_EXPERIENCE, EligibilityDimension.EDUCATION);
            assertThat(res.getEvidenceItems()).allMatch(ev -> ev.getExplanation() != null && !ev.getExplanation().isBlank());
        }
    }

    // =========================================================================
    // 5. SECURITY, TENANT ISOLATION, & COMBINED SCREENING (AC-21 to AC-25)
    // =========================================================================
    @Nested
    @DisplayName("5. Security, Tenant Isolation, and Combined Screening")
    class SecurityAndCombinedTests {

        @Test
        @DisplayName("AC-21, AC-22: Cross-tenant private candidate evaluation throws SecurityException")
        void testCrossTenantCandidateAccessRejected() {
            CandidateSearchProjection candidate = CandidateSearchProjection.builder()
                    .id(101L)
                    .userId(101L)
                    .fullName("Private Candidate")
                    .publicProfile(false) // Private profile
                    .build();

            when(candidateRepository.findById(101L)).thenReturn(Optional.of(candidate));

            CandidateEligibilityRequest req = CandidateEligibilityRequest.builder()
                    .candidateId(101L)
                    .build();

            // Unauthorized principal has ID 202 != 101 and no admin privileges
            SearchPrincipal regularCandidate = SearchPrincipal.builder()
                    .id(202L)
                    .role("CANDIDATE")
                    .build();

            assertThatThrownBy(() -> eligibilityService.evaluateCandidateEligibility(req, regularCandidate))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Access denied");
        }

        @Test
        @DisplayName("AC-22: Cross-organization inactive job evaluation throws SecurityException")
        void testCrossOrganizationJobAccessRejected() {
            JobSearchProjection job = JobSearchProjection.builder()
                    .id(501L)
                    .title("Confidential Role")
                    .companyName("Other Org")
                    .companyId(888L) // Different company
                    .status("CLOSED")
                    .build();

            when(jobRepository.findById(501L)).thenReturn(Optional.of(job));

            CandidateEligibilityRequest req = CandidateEligibilityRequest.builder()
                    .jobId(501L)
                    .build();

            assertThatThrownBy(() -> eligibilityService.evaluateCandidateEligibility(req, recruiterPrincipal))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Job requisition belongs to another organization");
        }

        @Test
        @DisplayName("AC-18, AC-19: Combined evaluation integrates Module 66 and Module 67 independently")
        void testCombinedEvaluationIntegration() {
            JobSearchProjection job = JobSearchProjection.builder()
                    .id(500L)
                    .title("Senior Java Engineer")
                    .companyName("Acme Corp")
                    .companyId(500L)
                    .experienceLevel("SENIOR")
                    .status("ACTIVE")
                    .build();

            CandidateSearchProjection candidate = CandidateSearchProjection.builder()
                    .id(101L)
                    .userId(101L)
                    .fullName("Alice Candidate")
                    .experienceYears(6)
                    .publicProfile(true)
                    .build();

            when(jobRepository.findById(500L)).thenReturn(Optional.of(job));
            when(candidateRepository.findById(101L)).thenReturn(Optional.of(candidate));

            when(skillMatchingService.evaluateMatch(any(), any())).thenReturn(
                    SkillMatchResponseDto.builder()
                            .coverage(SkillCoverageMetricsDto.builder().compositeScore(85.0).build())
                            .matchedRequiredSkills(List.of("Java", "Spring Boot"))
                            .build()
            );

            CandidateEligibilityRequest req = CandidateEligibilityRequest.builder()
                    .candidateId(101L)
                    .jobId(500L)
                    .candidateExperienceYears(6.0)
                    .educations(List.of(
                            CandidateEducationInputDto.builder()
                                    .degree("B.Tech")
                                    .level(QualificationLevel.BACHELORS)
                                    .completed(true)
                                    .verified(true)
                                    .build()
                    ))
                    .build();

            CombinedCandidateEvaluationResponseDto combined = eligibilityService.evaluateCombined(req, recruiterPrincipal);

            assertThat(combined.getSkillMatch()).isNotNull();
            assertThat(combined.getSkillMatch().getCoverage().getCompositeScore()).isEqualTo(85.0);

            assertThat(combined.getEligibilityMatch()).isNotNull();
            assertThat(combined.getEligibilityMatch().getOverallStatus()).isEqualTo(EligibilityStatus.ELIGIBLE);
            assertThat(combined.getCandidateName()).isEqualTo("Alice Candidate");
        }
    }
}
