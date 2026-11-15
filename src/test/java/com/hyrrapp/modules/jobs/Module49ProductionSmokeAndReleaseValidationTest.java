package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.deployment.DeploymentConfigurationException;
import com.hyrrapp.modules.application.controller.JobApplicationController;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.application.transparency.controller.ApplicationTransparencyController;
import com.hyrrapp.modules.application.transparency.dto.CandidateTimelineEventDto;
import com.hyrrapp.modules.application.transparency.entity.ApplicationResponseCommitment;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import com.hyrrapp.modules.application.transparency.repository.ApplicationResponseCommitmentRepository;
import com.hyrrapp.modules.application.transparency.service.ApplicationTransparencyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.featureflag.config.FeatureFlagProperties;
import com.hyrrapp.modules.featureflag.health.FeatureFlagHealthIndicator;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import com.hyrrapp.modules.jobs.dto.JobDetailDto;
import com.hyrrapp.modules.jobs.features.TrustedJobSearchCapabilitiesDto;
import com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureCapabilitiesController;
import com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags;
import com.hyrrapp.modules.jobs.observability.JobsSubsystemHealthIndicator;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.jobs.service.JobDetailsService;
import com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto;
import com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceService;
import com.hyrrapp.modules.recommendation.controller.CandidateJobMatchingController;
import com.hyrrapp.modules.recommendation.dto.response.JobCompatibilityResponseDto;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.search.controller.JobSearchController;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.service.JobSearchService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.SkillRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 49: Production Smoke Testing, Trust Signal Accuracy, Application Journey & Performance Validation Test Suite")
public class Module49ProductionSmokeAndReleaseValidationTest {

    @Autowired
    private JobSearchController jobSearchController;

    @Autowired
    private JobSearchService jobSearchService;

    @Autowired
    private JobDetailsService jobDetailsService;

    @Autowired
    private JobVerificationEvidenceService verificationEvidenceService;

    @Autowired
    private CandidateJobMatchingController matchingController;

    @Autowired
    private CandidateJobMatchingService candidateJobMatchingService;

    @Autowired
    private JobApplicationController applicationController;

    @Autowired
    private JobApplicationService jobApplicationService;

    @Autowired
    private ApplicationTransparencyController transparencyController;

    @Autowired
    private ApplicationTransparencyService transparencyService;

    @Autowired
    private FeatureEvaluationEngine evaluationEngine;

    @Autowired
    private FeatureFlagProperties featureFlagProperties;

    @Autowired
    private TrustedJobSearchFeatureCapabilitiesController capabilitiesController;

    @Autowired
    private FeatureFlagHealthIndicator featureFlagHealthIndicator;

    @Autowired(required = false)
    private JobsSubsystemHealthIndicator jobsSubsystemHealthIndicator;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyVerificationRepository companyVerificationRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobApplicationRepository applicationRepository;

    @Autowired
    private ApplicationResponseCommitmentRepository commitmentRepository;

    @Autowired
    private UserSavedJobRepository userSavedJobRepository;

    @Autowired
    private JobStarRepository jobStarRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private com.hyrrapp.modules.user.repository.UserDocumentRepository userDocumentRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.BillingAccountRepository billingAccountRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.entitlement.EntitlementOverrideRepository overrideRepository;

    private Company verifiedCompany;
    private Company unverifiedCompany;
    private Company pendingCompany;
    private Company rejectedCompany;

    private JobPosting verifiedJob;
    private JobPosting unverifiedJob;
    private JobPosting restrictedJob;

    private User candidateAlpha;
    private User candidateBeta;
    private User recruiterUser;

    private UserPrincipal candidateAlphaPrincipal;
    private UserPrincipal candidateBetaPrincipal;

    private Long verifiedJobId;
    private Long unverifiedJobId;
    private Long restrictedJobId;

    @BeforeEach
    void setUp() {
        evaluationEngine.clearCache();
        userSavedJobRepository.deleteAll();
        if (jobStarRepository != null) {
            jobStarRepository.deleteAll();
        }

        // 1. Seed Companies
        verifiedCompany = companyRepository.save(Company.builder()
                .name("Apex Cloud Systems")
                .domain("apexcloud.io")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        companyVerificationRepository.findByCompanyId(verifiedCompany.getId())
                .orElseGet(() -> companyVerificationRepository.save(CompanyVerification.builder()
                        .company(verifiedCompany)
                        .status(VerificationStatus.APPROVED)
                        .emailVerified(true)
                        .domainMatched(true)
                        .websiteVerified(true)
                        .reviewedAt(LocalDateTime.now())
                        .build()));

        pendingCompany = companyRepository.save(Company.builder()
                .name("Stealth AI Labs")
                .domain("stealthai.net")
                .status("ACTIVE")
                .verification("UNVERIFIED")
                .build());

        companyVerificationRepository.findByCompanyId(pendingCompany.getId())
                .orElseGet(() -> companyVerificationRepository.save(CompanyVerification.builder()
                        .company(pendingCompany)
                        .status(VerificationStatus.UNDER_REVIEW)
                        .emailVerified(true)
                        .domainMatched(false)
                        .websiteVerified(false)
                        .build()));

        rejectedCompany = companyRepository.save(Company.builder()
                .name("Unsanctioned Corp")
                .domain("unsanctioned.xyz")
                .status("SUSPENDED")
                .verification("UNVERIFIED")
                .build());

        companyVerificationRepository.findByCompanyId(rejectedCompany.getId())
                .orElseGet(() -> companyVerificationRepository.save(CompanyVerification.builder()
                        .company(rejectedCompany)
                        .status(VerificationStatus.REJECTED)
                        .emailVerified(false)
                        .domainMatched(false)
                        .build()));

        unverifiedCompany = companyRepository.save(Company.builder()
                .name("Early Seed Ventures")
                .domain("earlyseed.co")
                .status("ACTIVE")
                .verification("UNVERIFIED")
                .build());

        // 2. Seed Users
        candidateAlpha = userRepository.findByEmail("candidate.alpha@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Candidate Alpha")
                        .firstName("Candidate")
                        .lastName("Alpha")
                        .email("candidate.alpha@hyrrapp.com")
                        .password("HashPassword123!")
                        .role(Role.USER)
                        .active(true)
                        .build()));

        candidateBeta = userRepository.findByEmail("candidate.beta@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Candidate Beta")
                        .firstName("Candidate")
                        .lastName("Beta")
                        .email("candidate.beta@hyrrapp.com")
                        .password("HashPassword123!")
                        .role(Role.USER)
                        .active(true)
                        .build()));

        recruiterUser = userRepository.findByEmail("recruiter.apex@apexcloud.io")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Apex Recruiter")
                        .firstName("Apex")
                        .lastName("Recruiter")
                        .email("recruiter.apex@apexcloud.io")
                        .password("HashPassword123!")
                        .role(Role.RECRUITER)
                        .active(true)
                        .build()));

        candidateAlphaPrincipal = UserPrincipal.create(candidateAlpha, List.of());
        candidateBetaPrincipal = UserPrincipal.create(candidateBeta, List.of());

        if (billingAccountRepository != null && overrideRepository != null) {
            provisionCandidateEntitlement(candidateAlpha);
            provisionCandidateEntitlement(candidateBeta);
        }

        // Seed Primary Resumes for Candidates
        if (userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(candidateAlpha.getId()).isEmpty()) {
            userDocumentRepository.save(com.hyrrapp.modules.user.entity.UserDocument.builder()
                    .user(candidateAlpha)
                    .userId(candidateAlpha.getId())
                    .originalFilename("alpha-resume.pdf")
                    .storageReference("/storage/resumes/alpha.pdf")
                    .mimeType("application/pdf")
                    .fileSize(102400L)
                    .category("RESUME")
                    .primary(true)
                    .active(true)
                    .scanStatus("CLEAN")
                    .version(1)
                    .build());
        }
        if (userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(candidateBeta.getId()).isEmpty()) {
            userDocumentRepository.save(com.hyrrapp.modules.user.entity.UserDocument.builder()
                    .user(candidateBeta)
                    .userId(candidateBeta.getId())
                    .originalFilename("beta-resume.pdf")
                    .storageReference("/storage/resumes/beta.pdf")
                    .mimeType("application/pdf")
                    .fileSize(102400L)
                    .category("RESUME")
                    .primary(true)
                    .active(true)
                    .scanStatus("CLEAN")
                    .version(1)
                    .build());
        }

        // Recruiter Company Membership
        companyMemberRepository.findByCompanyIdAndUserId(verifiedCompany.getId(), recruiterUser.getId())
                .orElseGet(() -> companyMemberRepository.save(CompanyMember.builder()
                        .company(verifiedCompany)
                        .user(recruiterUser)
                        .role(com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER)
                        .status(CompanyMemberStatus.ACTIVE)
                        .title("Senior Talent Acquisition Partner")
                        .createdAt(LocalDateTime.now().minusMonths(6))
                        .updatedAt(LocalDateTime.now())
                        .build()));

        // 3. Seed Skills for matching
        Skill javaSkill = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.save(Skill.builder().name("Java").isActive(true).build()));
        Skill springSkill = skillRepository.findByNameIgnoreCase("Spring Boot")
                .orElseGet(() -> skillRepository.save(Skill.builder().name("Spring Boot").isActive(true).build()));

        if (!userSkillRepository.existsByUserIdAndSkillId(candidateAlpha.getId(), javaSkill.getId())) {
            userSkillRepository.save(UserSkill.builder()
                    .user(candidateAlpha)
                    .skill(javaSkill)
                    .proficiencyLevel("EXPERT")
                    .primary(true)
                    .build());
        }

        // 4. Seed Jobs
        verifiedJob = jobPostingRepository.save(JobPosting.builder()
                .title("Staff Reliability Architect")
                .company("Apex Cloud Systems")
                .companyId(verifiedCompany.getId())
                .userId(recruiterUser.getId())
                .postedBy(recruiterUser.getEmail())
                .description("Production reliability, distributed systems, and release governance.")
                .workMode("Remote")
                .location("Bengaluru, India")
                .employmentType("FULL_TIME")
                .department("Infrastructure")
                .experienceLevel("Lead / Staff")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .isSalaryDisclosed(true)
                .salaryMin(new BigDecimal("3500000"))
                .salaryMax(new BigDecimal("5500000"))
                .currency("INR")
                .skills("Java, Spring Boot, PostgreSQL, Redis, Kubernetes")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
        verifiedJobId = verifiedJob.getId();

        unverifiedJob = jobPostingRepository.save(JobPosting.builder()
                .title("Junior Web Developer")
                .company("Early Seed Ventures")
                .companyId(unverifiedCompany.getId())
                .description("Full-stack junior position.")
                .workMode("Hybrid")
                .location("Bengaluru, India")
                .employmentType("FULL_TIME")
                .department("Engineering")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .isSalaryDisclosed(false)
                .isSalaryNegotiable(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
        unverifiedJobId = unverifiedJob.getId();

        restrictedJob = jobPostingRepository.save(JobPosting.builder()
                .title("Confidential Internal Director")
                .company("Unsanctioned Corp")
                .companyId(rejectedCompany.getId())
                .description("Internal draft requisition.")
                .workMode("On-site")
                .location("Bengaluru, India")
                .status("DRAFT") // Non-active job
                .approvalStatus("PENDING_APPROVAL")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
        restrictedJobId = restrictedJob.getId();
    }

    // =========================================================================
    // SECTION 1: APPLICATION AVAILABILITY & HEALTH CONTRIBUTOR SMOKE TESTS
    // =========================================================================

    @Test
    @DisplayName("Smoke Test: Spring Boot application context loads and database connectivity is healthy")
    void shouldVerifyApplicationContextAndDatabaseConnectivity() {
        assertThat(jobPostingRepository.count()).isGreaterThan(0);
        assertThat(companyRepository.count()).isGreaterThan(0);
        assertThat(userRepository.count()).isGreaterThan(0);
    }

    @Test
    @DisplayName("Smoke Test: Feature flag and subsystem health contributors report UP status")
    void shouldVerifyActuatorHealthContributorsReportUp() {
        Health flagHealth = featureFlagHealthIndicator.health();
        assertThat(flagHealth.getStatus()).isEqualTo(Status.UP);
        assertThat(flagHealth.getDetails()).containsEntry("evaluationEngineStatus", "ACTIVE");

        if (jobsSubsystemHealthIndicator != null) {
            Health jobsHealth = jobsSubsystemHealthIndicator.health();
            assertThat(jobsHealth.getStatus()).isEqualTo(Status.UP);
        }
    }

    @Test
    @DisplayName("Smoke Test: Fail-fast validation rejects invalid feature flag configuration")
    void shouldRejectInvalidConfigurationOnStartup() {
        FeatureFlagProperties props = new FeatureFlagProperties();
        FeatureFlagProperties.FeatureFlagDefinition invalidDef = new FeatureFlagProperties.FeatureFlagDefinition();
        invalidDef.setRolloutPercentage(120); // Invalid percentage
        props.getFlags().put("invalid-smoke-flag", invalidDef);

        assertThatThrownBy(props::initAndValidate)
                .isInstanceOf(DeploymentConfigurationException.class)
                .hasMessageContaining("Invalid rollout-percentage '120'");
    }

    // =========================================================================
    // SECTION 2: SEARCH ENGINE SMOKE & BOUNDARY TESTS
    // =========================================================================

    @Test
    @DisplayName("Smoke Test: Search returns valid results with pagination metadata")
    void shouldExecuteValidJobSearchWithPaginationMetadata() {
        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query("Reliability")
                .location("Bengaluru")
                .build();

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(criteria, null);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isNotEmpty();
        assertThat(response.getContent().get(0).getId()).isEqualTo(verifiedJobId);
        assertThat(response.getTotalElements()).isGreaterThanOrEqualTo(1);
        assertThat(response.getPage()).isGreaterThanOrEqualTo(0);
        assertThat(response.getSize()).isGreaterThan(0);
    }

    @Test
    @DisplayName("Smoke Test: Search filters exclude non-matching criteria")
    void shouldApplySearchFiltersAccurately() {
        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query("NonExistentKeywordXYZ12345")
                .build();

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(criteria, null);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isEmpty();
        assertThat(response.getTotalElements()).isEqualTo(0);
    }

    @Test
    @DisplayName("Smoke Test: Ineligible non-public jobs (DRAFT/UNAPPROVED) are excluded from public search")
    void shouldExcludeIneligibleJobsFromPublicSearch() {
        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query("Confidential Internal Director")
                .build();

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(criteria, null);

        assertThat(response.getContent())
                .noneMatch(j -> j.getId().equals(restrictedJobId));
    }

    // =========================================================================
    // SECTION 3: JOB DETAILS & SEARCH-TO-DETAIL PARITY
    // =========================================================================

    @Test
    @DisplayName("Smoke Test: Valid job ID resolves to full JobDetailDto with search data parity")
    void shouldVerifySearchAndDetailDataParity() {
        // Retrieve search card representation
        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query("Reliability")
                .build();
        PageResponse<JobSearchResultDto> searchResponse = jobSearchService.searchJobs(criteria, null);
        JobSearchResultDto card = searchResponse.getContent().stream()
                .filter(j -> j.getId().equals(verifiedJobId))
                .findFirst()
                .orElseThrow();

        // Retrieve full job detail representation
        JobDetailDto detail = jobDetailsService.getJobDetails(verifiedJobId, candidateAlphaPrincipal);

        // Assert critical data parity across search card and detail page
        assertThat(detail.getId()).isEqualTo(card.getId());
        assertThat(detail.getTitle()).isEqualTo(card.getTitle());
        assertThat(detail.getCompany()).isEqualTo(card.getCompany());
        assertThat(detail.getLocation()).isEqualTo(card.getLocation());
        assertThat(detail.getWorkplaceType()).isEqualTo(card.getWorkplaceType());
        assertThat(detail.getIsCompanyVerified()).isEqualTo(card.getIsCompanyVerified());
        assertThat(detail.getSalaryMin()).isEqualByComparingTo(new BigDecimal(card.getSalaryMin()));
        assertThat(detail.getSalaryMax()).isEqualByComparingTo(new BigDecimal(card.getSalaryMax()));
    }

    @Test
    @DisplayName("Smoke Test: Missing optional compensation fields are handled safely")
    void shouldHandleUndisclosedCompensationWithoutErrors() {
        JobDetailDto detail = jobDetailsService.getJobDetails(unverifiedJobId, candidateAlphaPrincipal);

        assertThat(detail).isNotNull();
        assertThat(detail.getSalaryDisplay()).isEqualTo("Salary negotiable");
        assertThat(detail.getSalaryMin()).isNull();
        assertThat(detail.getSalaryMax()).isNull();
    }

    @Test
    @DisplayName("Smoke Test: Non-existent job ID returns 404 ResourceNotFoundException")
    void shouldReturnNotFoundForNonExistentJob() {
        assertThatThrownBy(() -> jobDetailsService.getJobDetails(999999999L, candidateAlphaPrincipal))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // =========================================================================
    // SECTION 4: TRUST SIGNAL ACCURACY & SOURCE-OF-TRUTH CONSISTENCY
    // =========================================================================

    @Test
    @DisplayName("Trust Signal: Approved company verification resolves authoritative VERIFIED evidence")
    void shouldResolveVerifiedTrustSignalAccurately() {
        JobVerificationEvidenceDto evidence = verificationEvidenceService.resolveVerificationEvidence(verifiedJobId);

        assertThat(evidence).isNotNull();
        assertThat(evidence.getJobId()).isEqualTo(verifiedJobId);

        // Employer evidence
        assertThat(evidence.getEmployerVerification().getStatus()).isEqualTo("VERIFIED");
        assertThat(evidence.getEmployerVerification().getIsVerified()).isTrue();
        assertThat(evidence.getEmployerVerification().getBadgeText()).isEqualTo("Verified Employer");
        assertThat(evidence.getEmployerVerification().getEmailDomainVerified()).isTrue();
        assertThat(evidence.getEmployerVerification().getBusinessWebsiteVerified()).isTrue();

        // Recruiter authorization
        assertThat(evidence.getRecruiterAuthorization().getHasRecruiter()).isTrue();
        assertThat(evidence.getRecruiterAuthorization().getIsAuthorized()).isTrue();
        assertThat(evidence.getRecruiterAuthorization().getAuthorizationStatus()).isEqualTo("AUTHORIZED");
        assertThat(evidence.getRecruiterAuthorization().getCompanyName()).isEqualTo("Apex Cloud Systems");

        // Job authenticity
        assertThat(evidence.getJobAuthenticity().getIsAuthenticityConfirmed()).isTrue();
        assertThat(evidence.getOverallAssessment()).isEqualTo("CONSISTENT_EVIDENCE");
    }

    @Test
    @DisplayName("Trust Signal: Unverified company resolves UNVERIFIED evidence with isVerified=false")
    void shouldResolveUnverifiedTrustSignalAccurately() {
        JobVerificationEvidenceDto evidence = verificationEvidenceService.resolveVerificationEvidence(unverifiedJobId);

        assertThat(evidence).isNotNull();
        assertThat(evidence.getEmployerVerification().getStatus()).isEqualTo("UNVERIFIED");
        assertThat(evidence.getEmployerVerification().getIsVerified()).isFalse();
        assertThat(evidence.getEmployerVerification().getBadgeText()).isEqualTo("Unverified Employer");
        assertThat(evidence.getOverallAssessment()).isEqualTo("LIMITED_EVIDENCE");
    }

    @Test
    @DisplayName("Trust Signal: Pending company verification resolves PENDING_REVIEW without claiming verified status")
    void shouldResolvePendingVerificationWithoutClaimingVerified() {
        JobPosting pendingJob = jobPostingRepository.save(JobPosting.builder()
                .title("ML Research Scientist")
                .company("Stealth AI Labs")
                .companyId(pendingCompany.getId())
                .description("AI model training")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .build());

        JobVerificationEvidenceDto evidence = verificationEvidenceService.resolveVerificationEvidence(pendingJob.getId());

        assertThat(evidence).isNotNull();
        assertThat(evidence.getEmployerVerification().getStatus()).isEqualTo("PENDING_REVIEW");
        assertThat(evidence.getEmployerVerification().getIsVerified()).isFalse();
        assertThat(evidence.getEmployerVerification().getBadgeText()).isEqualTo("Verification Pending");
    }

    @Test
    @DisplayName("Trust Signal: Conflicting recruiter signals (revoked membership) are flagged accurately")
    void shouldDetectConflictingRecruiterAuthorizationSignals() {
        // Suspend recruiter membership
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(verifiedCompany.getId(), recruiterUser.getId()).orElseThrow();
        member.setStatus(CompanyMemberStatus.SUSPENDED);
        companyMemberRepository.save(member);

        try {
            JobVerificationEvidenceDto evidence = verificationEvidenceService.resolveVerificationEvidence(verifiedJobId);

            assertThat(evidence).isNotNull();
            assertThat(evidence.getRecruiterAuthorization().getIsAuthorized()).isFalse();
            assertThat(evidence.getRecruiterAuthorization().getAuthorizationStatus()).isEqualTo("REVOKED");
            assertThat(evidence.getOverallAssessment()).isEqualTo("CONFLICTING_EVIDENCE");
            assertThat(evidence.getHasConflictingSignals()).isTrue();
        } finally {
            // Restore active membership
            member.setStatus(CompanyMemberStatus.ACTIVE);
            companyMemberRepository.save(member);
        }
    }

    // =========================================================================
    // SECTION 5: CANDIDATE-JOB MATCHING & EXPLANATION INTEGRITY
    // =========================================================================

    @Test
    @DisplayName("Matching Integrity: Exact skill matches produce evidence-backed matching response")
    void shouldEvaluateCandidateJobMatchingWithIntegrity() {
        JobCompatibilityResponseDto match = candidateJobMatchingService.evaluateJobCompatibility(
                candidateAlphaPrincipal, verifiedJobId
        );

        assertThat(match).isNotNull();
        assertThat(match.getJobId()).isEqualTo(verifiedJobId);
        assertThat(match.getCompatibilityScore()).isNotNull();
        assertThat(match.getCompatibilityScore()).isGreaterThanOrEqualTo(0.0);
        assertThat(match.getCompatibilityLevel()).isNotNull();

        if (match.getMatchedRequiredSkills() != null && !match.getMatchedRequiredSkills().isEmpty()) {
            assertThat(match.getMatchedRequiredSkills()).contains("Java");
        }
    }

    // =========================================================================
    // SECTION 6: CANDIDATE APPLICATION JOURNEY (JOURNEYS B, C, D, E, F)
    // =========================================================================

    @Test
    @DisplayName("Journey B: Save and revisit allows saving a job and cleanly removing saved state")
    void shouldExecuteSaveAndRevisitWorkflow() {
        // 1. Save Job
        boolean saved = jobSearchService.saveJob(verifiedJobId, candidateAlpha.getId());
        assertThat(saved).isTrue();
        assertThat(userSavedJobRepository.existsByUserIdAndJobId(candidateAlpha.getId(), verifiedJobId)).isTrue();

        // 2. Verified in Job Details (isStarred = true)
        JobDetailDto detail = jobDetailsService.getJobDetails(verifiedJobId, candidateAlphaPrincipal);
        assertThat(detail.getIsStarred()).isTrue();

        // 3. Unsave Job
        boolean unsaved = jobSearchService.unsaveJob(verifiedJobId, candidateAlpha.getId());
        assertThat(unsaved).isTrue();
        assertThat(userSavedJobRepository.existsByUserIdAndJobId(candidateAlpha.getId(), verifiedJobId)).isFalse();

        // 4. Re-check Job Details (isStarred = false)
        JobDetailDto updatedDetail = jobDetailsService.getJobDetails(verifiedJobId, candidateAlphaPrincipal);
        assertThat(updatedDetail.getIsStarred()).isFalse();
    }

    @Test
    @DisplayName("Journey C & D: Application submission succeeds and timeline reflects commitments")
    void shouldSubmitApplicationAndRetrieveTimeline() {
        Map<String, Object> formAnswers = new HashMap<>();
        formAnswers.put("candidate_phone", "+91 98765 43210");
        formAnswers.put("work_authorization", "Yes");
        formAnswers.put("sponsorship_needed", "No");

        JobApplicationSubmissionRequest subRequest = JobApplicationSubmissionRequest.builder()
                .coverLetter("I am an experienced reliability engineer applying to Apex Cloud.")
                .formAnswers(formAnswers)
                .build();

        // 1. Submit Application
        JobApplicationResponse response = jobApplicationService.applyForJob(
                verifiedJobId, subRequest, candidateAlpha.getEmail(), "idemp-smoke-49-" + UUID.randomUUID()
        );

        assertThat(response).isNotNull();
        assertThat(response.getId()).isNotNull();
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(response.getCompanyName()).isEqualTo("Apex Cloud Systems");
        Long appId = response.getId();

        // 2. Retrieve Application Details
        JobApplicationResponse fetched = jobApplicationService.getMyApplicationById(appId, candidateAlpha.getEmail());
        assertThat(fetched).isNotNull();
        assertThat(fetched.getId()).isEqualTo(appId);

        // 3. Seed and Retrieve Timeline & Response Commitment
        commitmentRepository.save(ApplicationResponseCommitment.builder()
                .application(applicationRepository.findById(appId).orElseThrow())
                .companyId(verifiedCompany.getId())
                .createdBy(recruiterUser)
                .commitmentType(CommitmentType.APPLICATION_SCREENING)
                .expectedResponseDate(LocalDateTime.now().plusDays(3))
                .status(CommitmentStatus.UPCOMING)
                .candidateExplanation("Initial screening review within 3 business days")
                .revisionCount(0)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());

        List<CandidateTimelineEventDto> timeline = transparencyService.getCandidateTimeline(appId, candidateAlpha.getEmail());
        assertThat(timeline).isNotEmpty();
    }

    @Test
    @DisplayName("Journey F: Cross-candidate privacy boundary blocks Candidate B from accessing Candidate A's application")
    void shouldEnforceCrossCandidatePrivacyBoundaries() {
        // Candidate Alpha submits an application
        Map<String, Object> formAnswers = new HashMap<>();
        formAnswers.put("candidate_phone", "+91 98765 43210");
        formAnswers.put("work_authorization", "Yes");
        formAnswers.put("sponsorship_needed", "No");

        JobApplicationSubmissionRequest subRequest = JobApplicationSubmissionRequest.builder()
                .coverLetter("Confidential candidate submission")
                .formAnswers(formAnswers)
                .build();
        JobApplicationResponse appAlpha = jobApplicationService.applyForJob(
                verifiedJobId, subRequest, candidateAlpha.getEmail(), "idemp-priv-" + UUID.randomUUID()
        );
        Long alphaAppId = appAlpha.getId();

        // Candidate Beta attempts to fetch Candidate Alpha's application -> 404 ResourceNotFoundException
        assertThatThrownBy(() -> jobApplicationService.getMyApplicationById(alphaAppId, candidateBeta.getEmail()))
                .isInstanceOf(ResourceNotFoundException.class);

        // Candidate Beta attempts to fetch Candidate Alpha's timeline -> 403 AccessDeniedException
        assertThatThrownBy(() -> transparencyService.getCandidateTimeline(alphaAppId, candidateBeta.getEmail()))
                .isInstanceOf(AccessDeniedException.class);
    }

    // =========================================================================
    // SECTION 7: FEATURE FLAGS & RELEASE STATE VERIFICATION
    // =========================================================================

    @Test
    @DisplayName("Release State: Capabilities controller exposes non-sensitive capability booleans")
    void shouldReturnPublicCapabilitiesManifest() {
        ResponseEntity<ApiResponse<TrustedJobSearchCapabilitiesDto>> response =
                capabilitiesController.getPublicCapabilities();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).isNotNull();
        assertThat(response.getBody().getData().isVerificationBadges()).isTrue();
        assertThat(response.getBody().getData().isExplainableMatch()).isTrue();
        assertThat(response.getBody().getData().isResponseCommitments()).isTrue();
        assertThat(response.getBody().getData().isEnhancedFilters()).isTrue();
    }

    @Test
    @DisplayName("Release State: Feature disablement fails open on basic search and preserves all data")
    @Transactional
    void shouldFailOpenOnSearchAndPreserveDataOnDisablement() {
        long appCountBefore = applicationRepository.count();
        long jobCountBefore = jobPostingRepository.count();

        // Disable enhanced filters flag
        FeatureFlagProperties.FeatureFlagDefinition def = featureFlagProperties.getFlag(TrustedJobSearchFeatureFlags.FLAG_ENHANCED_FILTERS);
        boolean original = def.isEnabled();
        try {
            def.setEnabled(false);
            evaluationEngine.clearCache();

            // Core search remains fully operational (fails open)
            JobSearchCriteria criteria = JobSearchCriteria.builder().query("Reliability").build();
            PageResponse<JobSearchResultDto> searchResult = jobSearchService.searchJobs(criteria, null);
            assertThat(searchResult).isNotNull();
            assertThat(searchResult.getContent()).isNotEmpty();

            // Zero data loss: counts are completely preserved
            assertThat(applicationRepository.count()).isEqualTo(appCountBefore);
            assertThat(jobPostingRepository.count()).isEqualTo(jobCountBefore);
        } finally {
            def.setEnabled(original);
            evaluationEngine.clearCache();
        }
    }

    // =========================================================================
    // SECTION 8: EVIDENCE-BASED PERFORMANCE BENCHMARKS (MEASURED WORKLOADS)
    // =========================================================================

    @Test
    @DisplayName("Performance Validation: Multi-iteration latency measurements across critical workflows")
    void shouldMeasureCriticalWorkloadPerformanceAccurately() {
        int iterations = 30;

        // Workload 1: Job Search
        List<Double> searchLatencies = new ArrayList<>();
        for (int i = 0; i < iterations; i++) {
            long start = System.nanoTime();
            jobSearchService.searchJobs(JobSearchCriteria.builder().query("Staff").build(), null);
            searchLatencies.add((System.nanoTime() - start) / 1_000_000.0);
        }

        // Workload 2: Job Details Retrieval
        List<Double> detailLatencies = new ArrayList<>();
        for (int i = 0; i < iterations; i++) {
            long start = System.nanoTime();
            jobDetailsService.getJobDetails(verifiedJobId, candidateAlphaPrincipal);
            detailLatencies.add((System.nanoTime() - start) / 1_000_000.0);
        }

        // Workload 3: Verification Evidence Resolution
        List<Double> evidenceLatencies = new ArrayList<>();
        for (int i = 0; i < iterations; i++) {
            long start = System.nanoTime();
            verificationEvidenceService.resolveVerificationEvidence(verifiedJobId);
            evidenceLatencies.add((System.nanoTime() - start) / 1_000_000.0);
        }

        // Compute percentiles for Workload 1 (Job Search)
        Collections.sort(searchLatencies);
        double p50Search = searchLatencies.get((int) (iterations * 0.50));
        double p95Search = searchLatencies.get((int) (iterations * 0.95));

        // Compute percentiles for Workload 2 (Job Detail)
        Collections.sort(detailLatencies);
        double p50Detail = detailLatencies.get((int) (iterations * 0.50));
        double p95Detail = detailLatencies.get((int) (iterations * 0.95));

        // Compute percentiles for Workload 3 (Verification Evidence)
        Collections.sort(evidenceLatencies);
        double p50Evidence = evidenceLatencies.get((int) (iterations * 0.50));
        double p95Evidence = evidenceLatencies.get((int) (iterations * 0.95));

        // Assert performance bounds: In isolated test environment, p95 must be under 250ms
        assertThat(p95Search).isLessThan(250.0);
        assertThat(p95Detail).isLessThan(250.0);
        assertThat(p95Evidence).isLessThan(250.0);
    }

    private void provisionCandidateEntitlement(User candidate) {
        if (billingAccountRepository == null || overrideRepository == null || candidate == null) return;
        var acct = billingAccountRepository.findByUserIdAndAccountType(
                candidate.getId(), com.hyrrapp.modules.billing.entity.BillingAccountType.INDIVIDUAL
        ).orElseGet(() -> billingAccountRepository.save(com.hyrrapp.modules.billing.entity.BillingAccountEntity.builder()
                .userId(candidate.getId())
                .accountType(com.hyrrapp.modules.billing.entity.BillingAccountType.INDIVIDUAL)
                .accountNumber("ACCT-CAND-" + candidate.getId())
                .billingEmail(candidate.getEmail())
                .billingName(candidate.getName() != null ? candidate.getName() : "Candidate")
                .currency("INR")
                .status(com.hyrrapp.modules.billing.entity.BillingAccountStatus.ACTIVE)
                .createdBy("SYSTEM_TEST")
                .updatedBy("SYSTEM_TEST")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build()));

        overrideRepository.save(com.hyrrapp.modules.billing.entitlement.EntitlementOverrideEntity.builder()
                .billingAccountId(acct.getId())
                .featureCode("candidate.applications.submission")
                .valueType(com.hyrrapp.modules.billing.entitlement.EntitlementValueType.UNLIMITED)
                .numericValue(-1L)
                .reason("Production smoke testing allowance")
                .grantedBy("SYSTEM_TEST")
                .effectiveFrom(LocalDateTime.now().minusDays(1))
                .effectiveTo(LocalDateTime.now().plusYears(1))
                .status(com.hyrrapp.modules.billing.entitlement.EntitlementStatus.ACTIVE)
                .build());

        overrideRepository.save(com.hyrrapp.modules.billing.entitlement.EntitlementOverrideEntity.builder()
                .billingAccountId(acct.getId())
                .featureCode("candidate.applications.active_concurrency")
                .valueType(com.hyrrapp.modules.billing.entitlement.EntitlementValueType.UNLIMITED)
                .numericValue(-1L)
                .reason("Production smoke testing allowance")
                .grantedBy("SYSTEM_TEST")
                .effectiveFrom(LocalDateTime.now().minusDays(1))
                .effectiveTo(LocalDateTime.now().plusYears(1))
                .status(com.hyrrapp.modules.billing.entitlement.EntitlementStatus.ACTIVE)
                .build());
    }
}

