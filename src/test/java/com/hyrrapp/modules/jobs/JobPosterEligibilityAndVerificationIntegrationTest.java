package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.controller.AdminPosterVerificationController;
import com.hyrrapp.modules.jobs.controller.IndividualPosterController;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.entity.IndividualPosterVerification;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import com.hyrrapp.modules.jobs.repository.IndividualPosterVerificationRepository;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.security.JobAuthorizationServiceImpl;
import com.hyrrapp.modules.jobs.service.IndividualPosterEligibilityService;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.impl.IndividualPosterEligibilityServiceImpl;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 09: Individual Job Poster Eligibility, Verification & Company Recruitment Permissions Integration Tests.
 */
@ExtendWith(MockitoExtension.class)
public class JobPosterEligibilityAndVerificationIntegrationTest {

    @Mock
    private IndividualPosterVerificationRepository verificationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private JobPostingQuotaRepository jobPostingQuotaRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock
    private EntitlementService entitlementService;
    @Mock
    private SuperAdminAuditLogService auditLogService;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private CacheManager cacheManager;

    private IndividualPosterEligibilityServiceImpl eligibilityService;
    private JobAuthorizationServiceImpl jobAuthorizationService;
    private JobManagementServiceImpl jobManagementService;
    private IndividualPosterController individualPosterController;
    private AdminPosterVerificationController adminPosterVerificationController;
    private JobManagementController jobManagementController;

    private User individualUser;
    private User recruiterUser;
    private User adminUser;
    private Company approvedCompany;
    private Company unapprovedCompany;

    @BeforeEach
    void setUp() {
        ObjectProvider<SuperAdminAuditLogService> auditLogProvider = mock(ObjectProvider.class);
        lenient().when(auditLogProvider.getIfAvailable()).thenReturn(auditLogService);

        ObjectProvider<RedisTemplate<String, Object>> redisProvider = mock(ObjectProvider.class);
        lenient().when(redisProvider.getIfAvailable()).thenReturn(redisTemplate);

        ObjectProvider<CacheManager> cacheProvider = mock(ObjectProvider.class);
        lenient().when(cacheProvider.getIfAvailable()).thenReturn(cacheManager);

        eligibilityService = new IndividualPosterEligibilityServiceImpl(
                verificationRepository,
                userRepository,
                jobPostingQuotaRepository,
                auditLogProvider,
                redisProvider,
                cacheProvider
        );

        ObjectProvider<IndividualPosterEligibilityService> eligibilityProvider = mock(ObjectProvider.class);
        lenient().when(eligibilityProvider.getIfAvailable()).thenReturn(eligibilityService);

        jobAuthorizationService = new JobAuthorizationServiceImpl(
                companyMemberRepository,
                companyAccessPolicyService,
                userRepository,
                auditLogProvider,
                eligibilityProvider
        );

        jobManagementService = new JobManagementServiceImpl(
                jobPostingRepository,
                companyRepository,
                null,
                companyAccessPolicyService,
                entitlementService,
                jobPostingQuotaRepository,
                mock(ObjectProvider.class),
                mock(ObjectProvider.class),
                auditLogProvider,
                mock(ObjectProvider.class)
        );
        jobManagementService.setUserRepository(userRepository);
        jobManagementService.setIndividualPosterEligibilityService(eligibilityService);

        individualPosterController = new IndividualPosterController(eligibilityService);
        adminPosterVerificationController = new AdminPosterVerificationController(eligibilityService);

        jobManagementController = new JobManagementController(jobManagementService);
        jobManagementController.setJobAuthorizationService(jobAuthorizationService);

        individualUser = User.builder()
                .id(101L)
                .email("independent.recruiter@example.com")
                .firstName("Alex")
                .lastName("Poster")
                .role(Role.USER)
                .active(true)
                .status("ACTIVE")
                .build();

        recruiterUser = User.builder()
                .id(102L)
                .email("recruiter@acmecorp.com")
                .firstName("Rachel")
                .lastName("Recruiter")
                .role(Role.USER)
                .active(true)
                .status("ACTIVE")
                .build();

        adminUser = User.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .firstName("Super")
                .lastName("Admin")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .status("ACTIVE")
                .build();

        approvedCompany = Company.builder()
                .id(201L)
                .name("Acme Corporation")
                .domain("acmecorp.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build();

        unapprovedCompany = Company.builder()
                .id(202L)
                .name("Pending Startups Inc")
                .domain("pendingstartups.com")
                .status("ACTIVE")
                .verificationStatus("PENDING")
                .verification("UNVERIFIED")
                .build();

        lenient().when(userRepository.findById(101L)).thenReturn(Optional.of(individualUser));
        lenient().when(userRepository.findByEmail(individualUser.getEmail())).thenReturn(Optional.of(individualUser));
        lenient().when(userRepository.findById(102L)).thenReturn(Optional.of(recruiterUser));
        lenient().when(userRepository.findByEmail(recruiterUser.getEmail())).thenReturn(Optional.of(recruiterUser));
        lenient().when(userRepository.findById(1L)).thenReturn(Optional.of(adminUser));
        lenient().when(userRepository.findByEmail(adminUser.getEmail())).thenReturn(Optional.of(adminUser));

        lenient().when(companyRepository.findById(201L)).thenReturn(Optional.of(approvedCompany));
        lenient().when(companyRepository.findById(202L)).thenReturn(Optional.of(unapprovedCompany));
    }

    @Nested
    @DisplayName("1. Individual Job Poster Eligibility & Verification Lifecycle Tests")
    class IndividualEligibilityLifecycleTests {

        @Test
        @DisplayName("Unrequested user can draft jobs but cannot publish")
        void testUnrequestedUserCanDraftButCannotPublish() {
            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.empty());

            PosterEligibilityDto eligibility = eligibilityService.getEligibility(101L, individualUser.getEmail());

            assertThat(eligibility.getVerificationStatus()).isEqualTo(PosterVerificationStatus.NOT_REQUESTED);
            assertThat(eligibility.isCanDraft()).isTrue();
            assertThat(eligibility.isCanPublish()).isFalse();
            assertThat(eligibility.isVerified()).isFalse();

            // Enforcing draft creation succeeds
            eligibilityService.enforcePostingEligibility(101L, "CREATE_DRAFT");

            // Enforcing publication fails with clear BadRequestException
            assertThatThrownBy(() -> eligibilityService.enforcePostingEligibility(101L, "PUBLISH_JOB"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Individual job poster verification is required before publishing");
        }

        @Test
        @DisplayName("Submitting verification transitions status to PENDING_REVIEW")
        void testSubmitVerificationTransitionsToPendingReview() {
            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.empty());
            when(verificationRepository.save(any(IndividualPosterVerification.class)))
                    .thenAnswer(inv -> {
                        IndividualPosterVerification v = inv.getArgument(0);
                        v.setId(501L);
                        return v;
                    });

            PosterVerificationRequest req = PosterVerificationRequest.builder()
                    .professionalTitle("Lead Talent Scout")
                    .organizationOrBusinessName("Apex Hiring Group")
                    .verificationMethod("WORK_EMAIL")
                    .workEmail("alex@apexhiring.com")
                    .websiteUrl("https://apexhiring.com")
                    .build();

            PosterVerificationResponse resp = eligibilityService.submitVerificationRequest(101L, individualUser.getEmail(), req);

            assertThat(resp.getStatus()).isEqualTo(PosterVerificationStatus.PENDING_REVIEW);
            assertThat(resp.isCanDraft()).isTrue();
            assertThat(resp.isCanPublish()).isFalse();
            assertThat(resp.getSubmittedAt()).isNotNull();

            verify(auditLogService, times(1)).logAction(
                    eq(101L), eq(individualUser.getEmail()), eq(501L), any(),
                    eq("POSTER_VERIFICATION_SUBMITTED"), anyString(), anyString(), any(), anyString(), any(), anyString()
            );
        }

        @Test
        @DisplayName("Pending review user can create drafts but cannot publish")
        void testPendingReviewUserCanDraftButCannotPublish() {
            IndividualPosterVerification pending = IndividualPosterVerification.builder()
                    .id(501L)
                    .userId(101L)
                    .status(PosterVerificationStatus.PENDING_REVIEW)
                    .professionalTitle("Tech Recruiter")
                    .build();
            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.of(pending));

            // Can draft
            eligibilityService.enforcePostingEligibility(101L, "CREATE_DRAFT");

            // Cannot publish
            assertThatThrownBy(() -> eligibilityService.enforcePostingEligibility(101L, "PUBLISH_JOB"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Verification pending");
        }

        @Test
        @DisplayName("Verified user can publish jobs")
        void testVerifiedUserCanPublishJobs() {
            IndividualPosterVerification verified = IndividualPosterVerification.builder()
                    .id(501L)
                    .userId(101L)
                    .status(PosterVerificationStatus.VERIFIED)
                    .expiresAt(LocalDateTime.now().plusMonths(12))
                    .build();
            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.of(verified));

            // Can draft & publish without exception
            eligibilityService.enforcePostingEligibility(101L, "CREATE_DRAFT");
            eligibilityService.enforcePostingEligibility(101L, "PUBLISH_JOB");
            eligibilityService.enforcePostingEligibility(101L, "SCHEDULE_JOB");

            assertThat(eligibilityService.isEligibleToPublish(101L)).isTrue();
            assertThat(eligibilityService.isEligibleToDraft(101L)).isTrue();
        }

        @Test
        @DisplayName("Suspended poster is blocked from both drafting and publishing")
        void testSuspendedPosterIsBlockedFromDraftingAndPublishing() {
            IndividualPosterVerification suspended = IndividualPosterVerification.builder()
                    .id(501L)
                    .userId(101L)
                    .status(PosterVerificationStatus.SUSPENDED)
                    .rejectionReason("Misleading job postings reported")
                    .build();
            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.of(suspended));

            assertThatThrownBy(() -> eligibilityService.enforcePostingEligibility(101L, "CREATE_DRAFT"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("suspended");

            assertThatThrownBy(() -> eligibilityService.enforcePostingEligibility(101L, "PUBLISH_JOB"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Posting privileges suspended");
        }

        @Test
        @DisplayName("Revoked poster is permanently blocked")
        void testRevokedPosterIsPermanentlyBlocked() {
            IndividualPosterVerification revoked = IndividualPosterVerification.builder()
                    .id(501L)
                    .userId(101L)
                    .status(PosterVerificationStatus.REVOKED)
                    .rejectionReason("Fraudulent recruitment activities")
                    .build();
            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.of(revoked));

            assertThatThrownBy(() -> eligibilityService.enforcePostingEligibility(101L, "CREATE_DRAFT"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("revoked");

            assertThatThrownBy(() -> eligibilityService.enforcePostingEligibility(101L, "PUBLISH_JOB"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Posting privileges revoked");
        }

        @Test
        @DisplayName("Expired verification blocks publication and triggers state transition")
        void testExpiredVerificationBlocksPublication() {
            IndividualPosterVerification expired = IndividualPosterVerification.builder()
                    .id(501L)
                    .userId(101L)
                    .status(PosterVerificationStatus.VERIFIED)
                    .expiresAt(LocalDateTime.now().minusDays(1)) // Expired yesterday
                    .build();
            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.of(expired));
            when(verificationRepository.save(any(IndividualPosterVerification.class))).thenAnswer(inv -> inv.getArgument(0));

            assertThatThrownBy(() -> eligibilityService.enforcePostingEligibility(101L, "PUBLISH_JOB"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("expired");

            assertThat(expired.getStatus()).isEqualTo(PosterVerificationStatus.EXPIRED);
        }
    }

    @Nested
    @DisplayName("2. Company Verification & Recruitment Permissions Tests")
    class CompanyRecruitmentPermissionsTests {

        @Test
        @DisplayName("Recruiter in an approved company can publish and manage lifecycle")
        void testApprovedCompanyAllowsRecruiterToPublish() {
            CompanyMember member = CompanyMember.builder()
                    .companyId(201L)
                    .userId(102L)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(201L, 102L)).thenReturn(Optional.of(member));

            UserPrincipal principal = UserPrincipal.builder()
                    .id(102L)
                    .email("recruiter@acmecorp.com")
                    .role(Role.USER)
                    .build();

            JobPosting job = JobPosting.builder()
                    .id(301L)
                    .companyId(201L)
                    .title("Backend Engineer")
                    .status("DRAFT")
                    .build();

            // checkCanPublishOrScheduleJob should pass without throwing
            jobAuthorizationService.checkCanPublishOrScheduleJob(job, principal);
        }

        @Test
        @DisplayName("Recruiter in an unverified company is blocked from publishing by companyAccessPolicyService")
        void testUnverifiedCompanyBlocksRecruiterPublishing() {
            CompanyMember member = CompanyMember.builder()
                    .companyId(202L)
                    .userId(102L)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByCompanyIdAndUserId(202L, 102L)).thenReturn(Optional.of(member));

            UserPrincipal principal = UserPrincipal.builder()
                    .id(102L)
                    .email("recruiter@acmecorp.com")
                    .role(Role.USER)
                    .build();

            JobPosting job = JobPosting.builder()
                    .id(302L)
                    .companyId(202L)
                    .title("Frontend Engineer")
                    .status("DRAFT")
                    .build();

            doThrow(new BadRequestException("Recruitment actions restricted: Company verification status is 'PENDING'"))
                    .when(companyAccessPolicyService).enforceRecruitmentAccess(eq(202L), eq(principal.getUsername()), eq("PUBLISH_JOB"));

            assertThatThrownBy(() -> jobAuthorizationService.checkCanPublishOrScheduleJob(job, principal))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Recruitment actions restricted");
        }

        @Test
        @DisplayName("Interviewer is blocked from creating, editing, and publishing jobs")
        void testInterviewerCannotCreateOrPublishJob() {
            CompanyMember interviewerMember = CompanyMember.builder()
                    .companyId(201L)
                    .userId(102L)
                    .role(CompanyRole.INTERVIEWER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(201L, 102L)).thenReturn(Optional.of(interviewerMember));

            UserPrincipal principal = UserPrincipal.builder()
                    .id(102L)
                    .email("recruiter@acmecorp.com")
                    .role(Role.USER)
                    .build();

            JobPosting job = JobPosting.builder()
                    .id(303L)
                    .companyId(201L)
                    .title("QA Engineer")
                    .status("DRAFT")
                    .build();

            // Cannot create
            assertThatThrownBy(() -> jobAuthorizationService.checkCanCreateJob(201L, principal))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("interviewers cannot create job postings");

            // Cannot edit
            assertThatThrownBy(() -> jobAuthorizationService.checkCanEditJob(job, principal))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("interviewers cannot edit job postings");

            // Cannot publish
            assertThatThrownBy(() -> jobAuthorizationService.checkCanPublishOrScheduleJob(job, principal))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("interviewers cannot publish");
        }

        @Test
        @DisplayName("Hiring manager cannot publish pending approval requisition directly")
        void testHiringManagerCannotPublishPendingRequisitionDirectly() {
            CompanyMember hmMember = CompanyMember.builder()
                    .companyId(201L)
                    .userId(102L)
                    .role(CompanyRole.HIRING_MANAGER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(201L, 102L)).thenReturn(Optional.of(hmMember));

            UserPrincipal principal = UserPrincipal.builder()
                    .id(102L)
                    .email("recruiter@acmecorp.com")
                    .role(Role.USER)
                    .build();

            JobPosting pendingJob = JobPosting.builder()
                    .id(304L)
                    .companyId(201L)
                    .title("Engineering Manager")
                    .status("PENDING_APPROVAL")
                    .build();

            assertThatThrownBy(() -> jobAuthorizationService.checkCanPublishOrScheduleJob(pendingJob, principal))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Hiring Managers cannot publish jobs directly; submit for approval instead");
        }
    }

    @Nested
    @DisplayName("3. Administrative Verification Workflows Tests")
    class AdminVerificationWorkflowsTests {

        @Test
        @DisplayName("Admin can approve pending verification request")
        void testAdminCanApproveVerificationRequest() {
            IndividualPosterVerification pending = IndividualPosterVerification.builder()
                    .id(601L)
                    .userId(101L)
                    .status(PosterVerificationStatus.PENDING_REVIEW)
                    .professionalTitle("Senior Recruiter")
                    .build();

            when(verificationRepository.findById(601L)).thenReturn(Optional.of(pending));
            when(verificationRepository.save(any(IndividualPosterVerification.class))).thenAnswer(inv -> inv.getArgument(0));

            AdminPosterDecisionRequest req = AdminPosterDecisionRequest.builder()
                    .decision("APPROVE")
                    .adminNotes("Verified via professional portfolio & LinkedIn")
                    .validityMonths(12)
                    .build();

            PosterVerificationResponse resp = eligibilityService.reviewVerification(601L, req, 1L, "superadmin@hyrrapp.com");

            assertThat(resp.getStatus()).isEqualTo(PosterVerificationStatus.VERIFIED);
            assertThat(resp.isCanPublish()).isTrue();
            assertThat(resp.getExpiresAt()).isAfter(LocalDateTime.now().plusMonths(11));
            assertThat(resp.getReviewedByUserId()).isEqualTo(1L);
        }

        @Test
        @DisplayName("Admin can reject verification request with documented reason")
        void testAdminCanRejectVerificationRequestWithReason() {
            IndividualPosterVerification pending = IndividualPosterVerification.builder()
                    .id(602L)
                    .userId(101L)
                    .status(PosterVerificationStatus.PENDING_REVIEW)
                    .build();

            when(verificationRepository.findById(602L)).thenReturn(Optional.of(pending));
            when(verificationRepository.save(any(IndividualPosterVerification.class))).thenAnswer(inv -> inv.getArgument(0));

            AdminPosterDecisionRequest req = AdminPosterDecisionRequest.builder()
                    .decision("REJECT")
                    .reason("Invalid business registration number provided.")
                    .adminNotes("Document unreadable.")
                    .build();

            PosterVerificationResponse resp = eligibilityService.reviewVerification(602L, req, 1L, "superadmin@hyrrapp.com");

            assertThat(resp.getStatus()).isEqualTo(PosterVerificationStatus.REJECTED);
            assertThat(resp.getRejectionReason()).isEqualTo("Invalid business registration number provided.");
            assertThat(resp.isCanPublish()).isFalse();
            assertThat(resp.isCanDraft()).isTrue();
        }

        @Test
        @DisplayName("Admin can suspend and reinstate posting privileges")
        void testAdminCanSuspendAndReinstatePrivileges() {
            IndividualPosterVerification active = IndividualPosterVerification.builder()
                    .id(603L)
                    .userId(101L)
                    .status(PosterVerificationStatus.VERIFIED)
                    .expiresAt(LocalDateTime.now().plusMonths(12))
                    .build();

            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.of(active));
            when(verificationRepository.save(any(IndividualPosterVerification.class))).thenAnswer(inv -> inv.getArgument(0));

            // Suspend
            PosterVerificationResponse suspended = eligibilityService.suspendPoster(101L, "Spam posting complaints", 1L, "superadmin@hyrrapp.com");
            assertThat(suspended.getStatus()).isEqualTo(PosterVerificationStatus.SUSPENDED);
            assertThat(suspended.isCanDraft()).isFalse();
            assertThat(suspended.isCanPublish()).isFalse();

            // Reinstate
            PosterVerificationResponse reinstated = eligibilityService.reinstatePoster(101L, 1L, "superadmin@hyrrapp.com");
            assertThat(reinstated.getStatus()).isEqualTo(PosterVerificationStatus.VERIFIED);
            assertThat(reinstated.isCanDraft()).isTrue();
            assertThat(reinstated.isCanPublish()).isTrue();
            assertThat(reinstated.getRejectionReason()).isNull();
        }
    }

    @Nested
    @DisplayName("4. Subscription Quota & Entitlement Integration Tests")
    class SubscriptionQuotaEntitlementTests {

        @Test
        @DisplayName("Free plan quota strictly enforces 1 lifetime post and maximum 1 active job")
        void testFreePlanQuotaEnforcesSingleLifetimePost() {
            JobPostingQuota freeQuota = JobPostingQuota.builder()
                    .id(701L)
                    .userId(101L)
                    .planTier("FREE")
                    .totalPostsAllocated(1)
                    .postsConsumed(1) // Lifetime post consumed
                    .maxActiveJobs(1)
                    .activeJobsCount(1)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(101L), any(LocalDateTime.class)))
                    .thenReturn(Optional.of(freeQuota));

            IndividualPosterVerification verified = IndividualPosterVerification.builder()
                    .userId(101L)
                    .status(PosterVerificationStatus.VERIFIED)
                    .expiresAt(LocalDateTime.now().plusMonths(12))
                    .build();
            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.of(verified));

            PosterEligibilityDto eligibility = eligibilityService.getEligibility(101L, individualUser.getEmail());

            assertThat(eligibility.isCanPostNewJob()).isFalse();
            assertThat(eligibility.getRemainingPosts()).isEqualTo(0);
            assertThat(eligibility.isCanPublish()).isFalse(); // Quota exhausted blocks new publishing
            assertThat(eligibility.isCanDraft()).isTrue(); // Drafts still permitted
        }

        @Test
        @DisplayName("Closing an active job releases active slot while preserving consumed lifetime count")
        void testClosingJobReleasesActiveSlotWithoutRestoringLifetimeAllowance() {
            JobPostingQuota freeQuota = JobPostingQuota.builder()
                    .id(702L)
                    .userId(101L)
                    .planTier("FREE")
                    .totalPostsAllocated(1)
                    .postsConsumed(1)
                    .maxActiveJobs(1)
                    .activeJobsCount(1)
                    .build();

            freeQuota.releaseActiveSlot();

            assertThat(freeQuota.getActiveJobsCount()).isEqualTo(0);
            assertThat(freeQuota.getPostsConsumed()).isEqualTo(1);
            assertThat(freeQuota.canPostNewJob()).isFalse(); // On free plan, postsConsumed >= totalAllocated prevents posting again!
        }
    }

    @Nested
    @DisplayName("5. REST Controller Endpoints Tests")
    class ControllerEndpointsTests {

        @Test
        @DisplayName("IndividualPosterController returns eligibility summary for authenticated user")
        void testIndividualPosterControllerGetEligibility() {
            when(verificationRepository.findByUserId(101L)).thenReturn(Optional.empty());

            UserPrincipal principal = UserPrincipal.builder()
                    .id(101L)
                    .email("independent.recruiter@example.com")
                    .role(Role.USER)
                    .build();

            ResponseEntity<ApiResponse<PosterEligibilityDto>> response = individualPosterController.getEligibility(principal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getVerificationStatus()).isEqualTo(PosterVerificationStatus.NOT_REQUESTED);
            assertThat(response.getBody().getData().isCanDraft()).isTrue();
            assertThat(response.getBody().getData().isCanPublish()).isFalse();
        }

        @Test
        @DisplayName("AdminPosterVerificationController queue pagination returns structured responses")
        void testAdminVerificationQueuePagination() {
            IndividualPosterVerification v = IndividualPosterVerification.builder()
                    .id(801L)
                    .userId(101L)
                    .status(PosterVerificationStatus.PENDING_REVIEW)
                    .professionalTitle("Recruiter")
                    .build();

            when(verificationRepository.findAll(any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(v), PageRequest.of(0, 10), 1));

            ResponseEntity<ApiResponse<PageResponse<PosterVerificationResponse>>> response =
                    adminPosterVerificationController.getVerificationQueue(null, 0, 10);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getContent()).hasSize(1);
            assertThat(response.getBody().getData().getContent().get(0).getId()).isEqualTo(801L);
        }
    }
}
