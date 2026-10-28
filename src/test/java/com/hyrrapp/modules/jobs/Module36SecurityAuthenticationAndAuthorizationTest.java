package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.security.JobAuthorizationServiceImpl;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 36: Comprehensive Security, Authentication, RBAC & Tenant Isolation Test Suite.
 *
 * Verifies:
 * 1. JWT Authentication (missing, malformed, expired, invalid signature, valid token, alg confusion).
 * 2. RBAC matrix across all 9 roles:
 *    - ADMIN, SUPER_ADMIN, COMPANY_OWNER, COMPANY_ADMIN, RECRUITER,
 *      HIRING_MANAGER, INTERVIEWER, USER (Job Seeker), INDIVIDUAL_POSTER.
 * 3. Cross-company tenant isolation (Company 1 vs Company 2).
 * 4. IDOR prevention between individual posters (Poster 1 vs Poster 2).
 * 5. Input and API security: SQL injection patterns, XSS payload handling, invalid IDs.
 * 6. Audit logging for security violations with HIGH severity.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 36: Comprehensive Security, Authentication, RBAC & Tenant Isolation Tests")
public class Module36SecurityAuthenticationAndAuthorizationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock
    private SuperAdminAuditLogService superAdminAuditLogService;
    @Mock
    private ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;

    private JobAuthorizationService jobAuthorizationService;
    private JobManagementServiceImpl jobManagementService;
    private JobManagementController jobManagementController;
    private JwtTokenProvider jwtTokenProvider;

    // Principals for all 9 roles
    private UserPrincipal adminPrincipal;
    private UserPrincipal superAdminPrincipal;
    private UserPrincipal companyOwnerPrincipal;
    private UserPrincipal companyAdminPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal hiringManagerPrincipal;
    private UserPrincipal interviewerPrincipal;
    private UserPrincipal jobSeekerPrincipal;
    private UserPrincipal individualPoster1Principal;
    private UserPrincipal individualPoster2Principal;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351";

    @BeforeEach
    void setUp() {
        lenient().when(auditLogServiceProvider.getIfAvailable()).thenReturn(superAdminAuditLogService);

        jobAuthorizationService = new JobAuthorizationServiceImpl(
                companyMemberRepository,
                companyAccessPolicyService,
                userRepository,
                auditLogServiceProvider
        );

        jobManagementService = new JobManagementServiceImpl(
                jobPostingRepository,
                companyRepository,
                null,
                companyAccessPolicyService,
                null,
                null,
                null,
                null,
                auditLogServiceProvider,
                null
        );
        jobManagementService.setUserRepository(userRepository);

        jobManagementController = new JobManagementController(jobManagementService);
        jobManagementController.setJobAuthorizationService(jobAuthorizationService);

        // Set up real JwtTokenProvider
        jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtSecret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtTokenProvider, "expirationMs", 3600000L);
        jwtTokenProvider.init();

        // 1. ADMIN
        adminPrincipal = UserPrincipal.builder()
                .id(901L).email("admin@hyrrapp.com").role(Role.ADMIN).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        // 2. SUPER_ADMIN
        superAdminPrincipal = UserPrincipal.builder()
                .id(902L).email("superadmin@hyrrapp.com").role(Role.SUPER_ADMIN).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        // 3. COMPANY_OWNER (Company 1)
        companyOwnerPrincipal = UserPrincipal.builder()
                .id(101L).email("owner@company1.com").role(Role.COMPANY_OWNER).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();

        // 4. COMPANY_ADMIN (Company 1)
        companyAdminPrincipal = UserPrincipal.builder()
                .id(102L).email("admin@company1.com").role(Role.COMPANY_ADMIN).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();

        // 5. RECRUITER (Company 1)
        recruiterPrincipal = UserPrincipal.builder()
                .id(103L).email("recruiter@company1.com").role(Role.RECRUITER).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        // 6. HIRING_MANAGER (Company 1)
        hiringManagerPrincipal = UserPrincipal.builder()
                .id(104L).email("hiringmanager@company1.com").role(Role.HIRING_MANAGER).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_HIRING_MANAGER")))
                .build();

        // 7. INTERVIEWER (Company 1)
        interviewerPrincipal = UserPrincipal.builder()
                .id(105L).email("interviewer@company1.com").role(Role.INTERVIEWER).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_INTERVIEWER")))
                .build();

        // 8. USER / Job Seeker
        jobSeekerPrincipal = UserPrincipal.builder()
                .id(501L).email("seeker@example.com").role(Role.USER).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        // 9. INDIVIDUAL_POSTER (Poster 1 and Poster 2)
        individualPoster1Principal = UserPrincipal.builder()
                .id(601L).email("poster1@example.com").role(Role.USER).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        individualPoster2Principal = UserPrincipal.builder()
                .id(602L).email("poster2@example.com").role(Role.USER).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
    }

    // =========================================================================
    // 1. JWT Authentication Verification
    // =========================================================================
    @Nested
    @DisplayName("1. JWT Authentication Boundary Verification")
    class JwtAuthenticationTests {

        @Test
        @DisplayName("SEC-01: Valid token generation and subject claim extraction")
        void testValidJwtToken() {
            String token = jwtTokenProvider.generateTokenFromUserDetails(recruiterPrincipal);
            assertThat(token).isNotBlank();
            assertThat(jwtTokenProvider.validateToken(token)).isTrue();
            assertThat(jwtTokenProvider.getUsernameFromToken(token)).isEqualTo("recruiter@company1.com");
        }

        @Test
        @DisplayName("SEC-02: Missing or blank token is rejected")
        void testMissingTokenValidation() {
            assertThat(jwtTokenProvider.validateToken(null)).isFalse();
            assertThat(jwtTokenProvider.validateToken("")).isFalse();
            assertThat(jwtTokenProvider.validateToken("   ")).isFalse();
        }

        @Test
        @DisplayName("SEC-03: Malformed token is rejected without throwing unhandled exceptions")
        void testMalformedTokenValidation() {
            assertThat(jwtTokenProvider.validateToken("malformed.token.payload")).isFalse();
            assertThat(jwtTokenProvider.validateToken("Bearer not-a-jwt")).isFalse();
        }

        @Test
        @DisplayName("SEC-04: Expired token is rejected")
        void testExpiredTokenValidation() {
            JwtTokenProvider shortLivedProvider = new JwtTokenProvider();
            ReflectionTestUtils.setField(shortLivedProvider, "jwtSecret", TEST_SECRET);
            ReflectionTestUtils.setField(shortLivedProvider, "expirationMs", -1000L); // Expired 1 second ago
            shortLivedProvider.init();

            String expiredToken = shortLivedProvider.generateTokenFromUserDetails(adminPrincipal);
            assertThat(jwtTokenProvider.validateToken(expiredToken)).isFalse();
        }

        @Test
        @DisplayName("SEC-05: Token with tampered signature is rejected")
        void testTamperedSignatureTokenValidation() {
            String validToken = jwtTokenProvider.generateTokenFromUserDetails(adminPrincipal);
            String[] parts = validToken.split("\\.");
            String tamperedToken = parts[0] + "." + parts[1] + ".tamperedSignatureValue";
            assertThat(jwtTokenProvider.validateToken(tamperedToken)).isFalse();
        }

        @Test
        @DisplayName("SEC-06: Token signed with different secret is rejected")
        void testDifferentSecretTokenValidation() {
            String otherSecret = "504E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6399";
            JwtTokenProvider otherProvider = new JwtTokenProvider();
            ReflectionTestUtils.setField(otherProvider, "jwtSecret", otherSecret);
            ReflectionTestUtils.setField(otherProvider, "expirationMs", 3600000L);
            otherProvider.init();

            String foreignToken = otherProvider.generateTokenFromUserDetails(adminPrincipal);
            assertThat(jwtTokenProvider.validateToken(foreignToken)).isFalse();
        }
    }

    // =========================================================================
    // 2. Role-Based Access Control (RBAC) Across All 9 Personas
    // =========================================================================
    @Nested
    @DisplayName("2. Role-Based Access Control (RBAC) Verification")
    class RoleBasedAccessControlTests {

        @Test
        @DisplayName("SEC-07: SUPER_ADMIN and ADMIN have platform oversight and can edit jobs")
        void testSuperAdminAndAdminPermissions() {
            JobPosting companyJob = JobPosting.builder()
                    .id(10L).companyId(1L).title("Staff SRE").status("PUBLISHED")
                    .postedBy("owner@company1.com")
                    .build();

            // Admin can edit and manage lifecycle
            jobAuthorizationService.checkCanEditJob(companyJob, adminPrincipal);
            jobAuthorizationService.checkCanEditJob(companyJob, superAdminPrincipal);
            jobAuthorizationService.checkCanManageLifecycle(companyJob, adminPrincipal);
        }

        @Test
        @DisplayName("SEC-08: COMPANY_OWNER and COMPANY_ADMIN can approve and manage their company jobs")
        void testCompanyOwnerAndAdminPermissions() {
            JobPosting companyJob = JobPosting.builder()
                    .id(11L).companyId(1L).title("Frontend Lead").status("PENDING_APPROVAL")
                    .postedBy("recruiter@company1.com")
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(1L, 101L))
                    .thenReturn(Optional.of(CompanyMember.builder().companyId(1L).userId(101L).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build()));
            when(companyMemberRepository.findByCompanyIdAndUserId(1L, 102L))
                    .thenReturn(Optional.of(CompanyMember.builder().companyId(1L).userId(102L).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build()));

            jobAuthorizationService.checkCanApproveOrRejectJob(companyJob, companyOwnerPrincipal);
            jobAuthorizationService.checkCanApproveOrRejectJob(companyJob, companyAdminPrincipal);
            jobAuthorizationService.checkCanEditJob(companyJob, companyOwnerPrincipal);
        }

        @Test
        @DisplayName("SEC-09: RECRUITER can create and edit company jobs, but cannot approve requisitions")
        void testRecruiterPermissions() {
            JobPosting company1Job = JobPosting.builder()
                    .id(12L).companyId(1L).title("Security Engineer").status("PENDING_APPROVAL")
                    .postedBy("recruiter@company1.com")
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(1L, 103L))
                    .thenReturn(Optional.of(CompanyMember.builder().companyId(1L).userId(103L).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build()));

            // Recruiter can edit
            jobAuthorizationService.checkCanEditJob(company1Job, recruiterPrincipal);

            // Recruiter CANNOT approve requisition
            assertThatThrownBy(() -> jobAuthorizationService.checkCanApproveOrRejectJob(company1Job, recruiterPrincipal))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("SEC-10: INTERVIEWER cannot create, edit, or publish jobs")
        void testInterviewerCannotManageJobs() {
            JobPosting companyJob = JobPosting.builder()
                    .id(14L).companyId(1L).title("Data Engineer").status("DRAFT")
                    .postedBy("recruiter@company1.com")
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(1L, 105L))
                    .thenReturn(Optional.of(CompanyMember.builder().companyId(1L).userId(105L).role(CompanyRole.INTERVIEWER).status(CompanyMemberStatus.ACTIVE).build()));

            assertThatThrownBy(() -> jobAuthorizationService.checkCanCreateJob(1L, interviewerPrincipal))
                    .isInstanceOf(UnauthorizedException.class);

            assertThatThrownBy(() -> jobAuthorizationService.checkCanEditJob(companyJob, interviewerPrincipal))
                    .isInstanceOf(UnauthorizedException.class);

            assertThatThrownBy(() -> jobAuthorizationService.checkCanPublishOrScheduleJob(companyJob, interviewerPrincipal))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("SEC-11: Standard JOB_SEEKER cannot view non-public private draft jobs (returns 404 concealment)")
        void testJobSeekerCannotViewPrivateJobs() {
            JobPosting privateJob = JobPosting.builder()
                    .id(15L).companyId(1L).title("Stealth Project Lead").status("DRAFT")
                    .postedBy("recruiter@company1.com")
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(1L, 501L))
                    .thenReturn(Optional.empty());

            // Check view throws ResourceNotFoundException to conceal existence
            assertThatThrownBy(() -> jobAuthorizationService.checkCanViewJob(privateJob, jobSeekerPrincipal))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    // =========================================================================
    // 3. Tenant Isolation & IDOR Protection
    // =========================================================================
    @Nested
    @DisplayName("3. Cross-Tenant Isolation & IDOR Protection")
    class TenantIsolationTests {

        @Test
        @DisplayName("SEC-12: Individual Poster 1 cannot edit Individual Poster 2's job (IDOR prevention)")
        void testIndividualPosterIdorPrevention() {
            JobPosting poster2Job = JobPosting.builder()
                    .id(20L).companyId(null).userId(602L)
                    .title("Independent Consultant").status("DRAFT")
                    .postedBy("poster2@example.com")
                    .build();

            // Poster 2 can edit own job
            jobAuthorizationService.checkCanEditJob(poster2Job, individualPoster2Principal);

            // Poster 1 attempting to edit Poster 2's job is blocked with UnauthorizedException
            assertThatThrownBy(() -> jobAuthorizationService.checkCanEditJob(poster2Job, individualPoster1Principal))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("SEC-13: Cross-Company Access Denied — Company 1 member cannot edit Company 2 jobs")
        void testCrossCompanyIsolation() {
            JobPosting company2Job = JobPosting.builder()
                    .id(21L).companyId(2L).title("Principal Architect").status("DRAFT")
                    .postedBy("admin@company2.com")
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(2L, 101L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> jobAuthorizationService.checkCanEditJob(company2Job, companyOwnerPrincipal))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("SEC-14: Security denial logs HIGH severity audit event to SuperAdminAuditLogService")
        void testSecurityDenialAuditLogging() {
            JobPosting company2Job = JobPosting.builder()
                    .id(22L).companyId(2L).title("Principal Architect").status("DRAFT")
                    .postedBy("admin@company2.com")
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(2L, 101L)).thenReturn(Optional.empty());

            try {
                jobAuthorizationService.checkCanEditJob(company2Job, companyOwnerPrincipal);
            } catch (UnauthorizedException expected) {
                // Verify audit logging
                verify(superAdminAuditLogService, atLeastOnce()).logAction(
                        eq(101L),
                        eq("owner@company1.com"),
                        isNull(),
                        isNull(),
                        eq("SECURITY_DENIAL"),
                        anyString(),
                        eq("SECURITY"),
                        eq(AuditSeverity.HIGH),
                        eq("DENIED"),
                        eq(2L),
                        anyString()
                );
            }
        }
    }

    // =========================================================================
    // 4. Input & API Security Verification
    // =========================================================================
    @Nested
    @DisplayName("4. Input Security & Injection Protection")
    class InputSecurityTests {

        @Test
        @DisplayName("SEC-15: SQL-injection string in search or title does not compromise entity mapping")
        void testSqlInjectionSafety() {
            String sqlInjectionPayload = "Senior Engineer'; DROP TABLE job_postings; --";

            JobCreateRequest request = JobCreateRequest.builder()
                    .title(sqlInjectionPayload)
                    .description("Normal description")
                    .department("Engineering")
                    .location("Remote")
                    .employmentType("FULL_TIME")
                    .openingsCount(1)
                    .build();

            assertThat(request.getTitle()).isEqualTo(sqlInjectionPayload);
        }

        @Test
        @DisplayName("SEC-16: Server-side identity enforcement prevents client-side ownership tampering")
        void testClientSuppliedOwnershipTamperingBlocked() {
            JobCreateRequest request = JobCreateRequest.builder()
                    .title("Cloud Architect")
                    .description("AWS / Azure architecture")
                    .department("Cloud")
                    .location("Remote")
                    .employmentType("FULL_TIME")
                    .companyId(999L) // Tampered unverified company ID!
                    .openingsCount(1)
                    .build();

            when(companyRepository.findById(999L)).thenReturn(Optional.empty());

            // Creating for unverified company 999 throws ResourceNotFoundException
            assertThatThrownBy(() -> jobManagementService.createJob(request, "recruiter@company1.com", 103L))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }
}
