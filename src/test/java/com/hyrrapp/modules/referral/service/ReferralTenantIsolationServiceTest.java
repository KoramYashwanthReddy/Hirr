package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.common.tenant.TenantDataIsolationGuard;
import com.hyrrapp.common.tenant.TenantSecurityAuditLogger;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.*;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.security.ReferralDatabaseTenantContextManager;
import com.hyrrapp.modules.referral.service.impl.ReferralAuthorizationServiceImpl;
import com.hyrrapp.modules.referral.service.impl.ReferralTenantIsolationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 06: Multi-Tenant Referral Isolation & Database Security Enforcement Tests")
class ReferralTenantIsolationServiceTest {

    private static final Long COMPANY_A = 101L;
    private static final Long COMPANY_B = 202L;
    private static final Long USER_COMPANY_A = 1001L;

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyReferralPolicyRepository policyRepository;
    @Mock
    private ReferralCampaignRepository campaignRepository;
    @Mock
    private ReferralLinkRepository linkRepository;
    @Mock
    private ReferralSubmissionRepository submissionRepository;
    @Mock
    private ReferralRewardEligibilityRepository rewardEligibilityRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private ReferralDatabaseTenantContextManager databaseTenantContextManager;
    @Mock
    private TenantSecurityAuditLogger securityAuditLogger;

    private TenantDataIsolationGuard isolationGuard;
    private ReferralAuthorizationService authorizationService;
    private ReferralTenantIsolationServiceImpl service;

    @BeforeEach
    void setUp() {
        TenantContextHolder.clear();
        isolationGuard = new TenantDataIsolationGuard(securityAuditLogger);
        authorizationService = new ReferralAuthorizationServiceImpl(companyMemberRepository, companyRepository);
        service = new ReferralTenantIsolationServiceImpl(
                authorizationService,
                databaseTenantContextManager,
                companyMemberRepository,
                companyRepository,
                userRepository,
                policyRepository,
                campaignRepository,
                linkRepository,
                submissionRepository,
                rewardEligibilityRepository,
                jobPostingRepository,
                jobApplicationRepository,
                securityAuditLogger
        );
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    private Authentication createAuth(Long userId, Role platformRole) {
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + platformRole.name()));
        UserPrincipal principal = new UserPrincipal(
                userId,
                "user" + userId + "@hyrrapp.com",
                "pw_hash",
                "Test",
                "User",
                platformRole,
                true,
                authorities
        );
        return new UsernamePasswordAuthenticationToken(principal, null, authorities);
    }

    private void mockActiveMembership(Long companyId, Long userId, CompanyRole role) {
        Company company = new Company();
        company.setId(companyId);
        company.setName("Company " + companyId);
        company.setStatus("VERIFIED");
        company.setDeleted(false);
        lenient().when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        CompanyMember member = new CompanyMember();
        member.setCompany(company);
        member.setRole(role);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(member));
    }

    @Test
    void platformAdminExplicitTenantRemainsDatabaseScoped() {
        mockActiveMembership(COMPANY_A, USER_COMPANY_A, CompanyRole.COMPANY_ADMIN);
        Authentication admin = createAuth(USER_COMPANY_A, Role.SUPER_ADMIN);

        service.resolveTrustedTenantContext(admin, COMPANY_A);

        verify(databaseTenantContextManager).bindDatabaseTenantContext(COMPANY_A, USER_COMPANY_A, false);
    }

    @Test
    void failedDatabaseBindingDoesNotPublishTenantThreadContext() {
        mockActiveMembership(COMPANY_A, USER_COMPANY_A, CompanyRole.COMPANY_ADMIN);
        Authentication member = createAuth(USER_COMPANY_A, Role.USER);
        doThrow(new IllegalStateException("binding failed")).when(databaseTenantContextManager)
                .bindDatabaseTenantContext(COMPANY_A, USER_COMPANY_A, false);

        assertThatThrownBy(() -> service.resolveTrustedTenantContext(member, COMPANY_A))
                .isInstanceOf(IllegalStateException.class);
        assertThat(TenantContextHolder.getContext()).isNull();
    }

    @Test
    void platformWideContextRequiresAdminAndBindsAuditedBypass() {
        Authentication admin = createAuth(USER_COMPANY_A, Role.SUPER_ADMIN);
        service.resolveTrustedPlatformContext(admin);
        verify(databaseTenantContextManager).bindDatabaseTenantContext(null, USER_COMPANY_A, true);

        Authentication member = createAuth(USER_COMPANY_A, Role.USER);
        assertThatThrownBy(() -> service.resolveTrustedPlatformContext(member))
                .isInstanceOf(ReferralAccessDeniedException.class);
    }

    // =========================================================================
    // TEST GROUP A: Tenant Context Resolution & Fail-Closed Guard
    // =========================================================================

    @Test
    @DisplayName("Group A.1: Valid active company member establishes verified tenant context")
    void shouldVerifyValidTenantContextForActiveMember() {
        mockActiveMembership(COMPANY_A, USER_COMPANY_A, CompanyRole.COMPANY_ADMIN);
        when(databaseTenantContextManager.isPostgreSqlConnection()).thenReturn(true);
        Authentication auth = createAuth(USER_COMPANY_A, Role.USER);

        ReferralTenantContextVerificationRequest req = ReferralTenantContextVerificationRequest.builder()
                .requestedCompanyId(COMPANY_A)
                .requestSource("HEADER_X_COMPANY_ID")
                .build();

        ReferralTenantContextVerificationResultDto result = service.verifyTenantContext(auth, req);

        assertThat(result.isVerified()).isTrue();
        assertThat(result.getDecision()).isEqualTo("ALLOWED");
        assertThat(result.getResolvedTenantId()).isEqualTo(COMPANY_A);
        assertThat(result.getResolvedCompanyRole()).isEqualTo("COMPANY_ADMIN");
        assertThat(result.isDatabaseSessionContextSet()).isTrue();
        // Verify context cleaned up in finally block
        assertThat(TenantContextHolder.getTenantId()).isNull();
    }

    @Test
    @DisplayName("Group A.2: User without membership in Company B is denied tenant context (REF-TENANT-001)")
    void shouldDenyTenantContextWhenUserNotMemberOfCompanyB() {
        mockActiveMembership(COMPANY_A, USER_COMPANY_A, CompanyRole.COMPANY_ADMIN);
        Company companyB = new Company();
        companyB.setId(COMPANY_B);
        companyB.setStatus("VERIFIED");
        companyB.setDeleted(false);
        when(companyRepository.findById(COMPANY_B)).thenReturn(Optional.of(companyB));
        when(companyMemberRepository.findByCompanyIdAndUserId(COMPANY_B, USER_COMPANY_A)).thenReturn(Optional.empty());

        Authentication auth = createAuth(USER_COMPANY_A, Role.USER);
        ReferralTenantContextVerificationRequest req = ReferralTenantContextVerificationRequest.builder()
                .requestedCompanyId(COMPANY_B)
                .build();

        ReferralTenantContextVerificationResultDto result = service.verifyTenantContext(auth, req);

        assertThat(result.isVerified()).isFalse();
        assertThat(result.getDecision()).isEqualTo("DENIED");
        assertThat(result.getHttpStatus()).isEqualTo(403);
        assertThat(result.getRuleId()).isEqualTo("REF-TENANT-001");
    }

    @Test
    @DisplayName("Group A.3: Suspended company is denied tenant context")
    void shouldDenyTenantContextWhenCompanySuspended() {
        Company suspendedCompany = new Company();
        suspendedCompany.setId(COMPANY_A);
        suspendedCompany.setStatus("SUSPENDED");
        suspendedCompany.setDeleted(false);
        when(companyRepository.findById(COMPANY_A)).thenReturn(Optional.of(suspendedCompany));

        Authentication auth = createAuth(USER_COMPANY_A, Role.USER);
        ReferralTenantContextVerificationRequest req = ReferralTenantContextVerificationRequest.builder()
                .requestedCompanyId(COMPANY_A)
                .build();

        ReferralTenantContextVerificationResultDto result = service.verifyTenantContext(auth, req);

        assertThat(result.isVerified()).isFalse();
        assertThat(result.getDecision()).isEqualTo("DENIED");
        assertThat(result.getRationale()).contains("inactive or suspended");
    }

    @Test
    @DisplayName("Group A.4: TenantDataIsolationGuard.assertStrictBelongsToTenant fails closed when TenantContextHolder is null")
    void shouldFailClosedWhenTenantContextIsNull() {
        TenantContextHolder.clear();

        assertThatThrownBy(() -> isolationGuard.assertStrictBelongsToTenant(COMPANY_A, "ReferralCampaign", 500L))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("A verified tenant context is required");
    }

    // =========================================================================
    // TEST GROUP B: Cross-Tenant Resource Isolation (Campaigns, Policies, Bulk Operations)
    // =========================================================================

    @Test
    @DisplayName("Group B.1: Company A user cannot read Company B campaign by ID — returns 404 without leaking existence")
    void shouldBlockCrossTenantCampaignReadById() {
        mockActiveMembership(COMPANY_A, USER_COMPANY_A, CompanyRole.COMPANY_ADMIN);
        Authentication auth = createAuth(USER_COMPANY_A, Role.USER);
        when(campaignRepository.findByIdAndCompanyId(9001L, COMPANY_A)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCampaignScoped(auth, COMPANY_A, 9001L))
                .isInstanceOf(ReferralNotFoundException.class)
                .hasMessageContaining("Referral campaign not found");
    }

    @Test
    @DisplayName("Group B.2: Company A user listing campaigns receives only Company A records")
    void shouldListOnlyCompanyACampaigns() {
        mockActiveMembership(COMPANY_A, USER_COMPANY_A, CompanyRole.COMPANY_ADMIN);
        Authentication auth = createAuth(USER_COMPANY_A, Role.USER);

        ReferralCampaignEntity campA = ReferralCampaignEntity.builder()
                .id(10L)
                .companyId(COMPANY_A)
                .campaignCode("CAMP-A-01")
                .name("Company A Engineering Campaign")
                .build();
        when(campaignRepository.findByCompanyId(eq(COMPANY_A), any()))
                .thenReturn(new PageImpl<>(List.of(campA)));

        Page<ReferralCampaignEntity> page = service.listCampaignsScoped(auth, COMPANY_A, PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getCompanyId()).isEqualTo(COMPANY_A);
    }

    @Test
    @DisplayName("Group B.3: Updating a campaign cannot reassign companyId to another tenant (REF-TENANT-003)")
    void shouldRejectCampaignTenantReassignmentOnUpdate() {
        mockActiveMembership(COMPANY_A, USER_COMPANY_A, CompanyRole.COMPANY_ADMIN);
        Authentication auth = createAuth(USER_COMPANY_A, Role.USER);

        ReferralCampaignEntity maliciousMutation = ReferralCampaignEntity.builder()
                .id(10L)
                .companyId(COMPANY_B) // Attempted reassignment to Company B!
                .name("Hijacked Title")
                .build();

        assertThatThrownBy(() -> service.updateCampaignScoped(auth, COMPANY_A, 10L, maliciousMutation))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .satisfies(ex -> {
                    ReferralAccessDeniedException rade = (ReferralAccessDeniedException) ex;
                    assertThat(rade.getRuleId()).isEqualTo("REF-TENANT-003");
                });
    }

    @Test
    @DisplayName("Group B.4: Bulk load atomically rejects mixed-tenant batch containing Company A and Company B IDs (REF-TENANT-004)")
    void shouldAtomicallyRejectMixedTenantBulkCampaignLoad() {
        mockActiveMembership(COMPANY_A, USER_COMPANY_A, CompanyRole.COMPANY_ADMIN);
        Authentication auth = createAuth(USER_COMPANY_A, Role.USER);

        ReferralCampaignEntity campA = ReferralCampaignEntity.builder().id(1L).companyId(COMPANY_A).build();
        when(campaignRepository.findByIdInAndCompanyId(eq(Set.of(1L, 2L)), eq(COMPANY_A)))
                .thenReturn(List.of(campA));

        assertThatThrownBy(() -> service.bulkLoadCampaignsScoped(auth, COMPANY_A, List.of(1L, 2L)))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .satisfies(ex -> {
                    ReferralAccessDeniedException rade = (ReferralAccessDeniedException) ex;
                    assertThat(rade.getRuleId()).isEqualTo("REF-TENANT-004");
                });
    }

    // =========================================================================
    // TEST GROUP C: Cross-Entity Relational Integrity
    // =========================================================================

    @Test
    @DisplayName("Group C.1: Rejects linking a Company A referral submission to a Company B campaign (REF-TENANT-002)")
    void shouldRejectCrossTenantCampaignReference() {
        when(campaignRepository.findByIdAndCompanyId(500L, COMPANY_A)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.validateCrossEntityTenantIntegrity(COMPANY_A, 500L, null, null, null, null))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .satisfies(ex -> {
                    ReferralAccessDeniedException rade = (ReferralAccessDeniedException) ex;
                    assertThat(rade.getRuleId()).isEqualTo("REF-TENANT-002");
                });
    }

    @Test
    @DisplayName("Group C.2: Rejects linking a Company A referral submission to a Company B referral link (REF-TENANT-002)")
    void shouldRejectCrossTenantReferralLinkReference() {
        ReferralCampaignEntity campA = ReferralCampaignEntity.builder().id(10L).companyId(COMPANY_A).build();
        when(campaignRepository.findByIdAndCompanyId(10L, COMPANY_A)).thenReturn(Optional.of(campA));
        when(linkRepository.findByIdAndCompanyId(600L, COMPANY_A)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.validateCrossEntityTenantIntegrity(COMPANY_A, 10L, 600L, null, null, null))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .satisfies(ex -> {
                    ReferralAccessDeniedException rade = (ReferralAccessDeniedException) ex;
                    assertThat(rade.getRuleId()).isEqualTo("REF-TENANT-002");
                });
    }

    @Test
    @DisplayName("Group C.3: Rejects linking a Company A campaign or submission to a Company B JobPosting (REF-TENANT-002)")
    void shouldRejectCrossTenantJobPostingReference() {
        JobPosting companyBJob = new JobPosting();
        companyBJob.setId(777L);
        companyBJob.setCompanyId(COMPANY_B);
        when(jobPostingRepository.findById(777L)).thenReturn(Optional.of(companyBJob));

        assertThatThrownBy(() -> service.validateCrossEntityTenantIntegrity(COMPANY_A, null, null, 777L, null, null))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .satisfies(ex -> {
                    ReferralAccessDeniedException rade = (ReferralAccessDeniedException) ex;
                    assertThat(rade.getRuleId()).isEqualTo("REF-TENANT-002");
                });
    }

    @Test
    @DisplayName("Group C.4: Rejects linking a Company A submission to a Company B JobApplication (REF-TENANT-002)")
    void shouldRejectCrossTenantJobApplicationReference() {
        JobApplication companyBApp = new JobApplication();
        companyBApp.setId(888L);
        companyBApp.setCompanyId(COMPANY_B);
        companyBApp.setJobId(777L);
        when(jobApplicationRepository.findById(888L)).thenReturn(Optional.of(companyBApp));

        assertThatThrownBy(() -> service.validateCrossEntityTenantIntegrity(COMPANY_A, null, null, null, 888L, null))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .satisfies(ex -> {
                    ReferralAccessDeniedException rade = (ReferralAccessDeniedException) ex;
                    assertThat(rade.getRuleId()).isEqualTo("REF-TENANT-002");
                });
    }

    // =========================================================================
    // TEST GROUP D: Background Jobs, Scheduled Tasks & Event Payload Isolation
    // =========================================================================

    @Test
    @DisplayName("Group D.1: executeInValidatedTenantContext validates membership, binds context on worker thread, and cleans up in finally")
    void shouldExecuteBackgroundTaskInValidatedTenantContextAndCleanup() {
        mockActiveMembership(COMPANY_A, USER_COMPANY_A, CompanyRole.RECRUITER);
        User user = new User();
        user.setId(USER_COMPANY_A);
        user.setEmail("worker@hyrrapp.com");
        user.setRole(Role.USER);
        user.setEnabled(true);
        lenient().when(userRepository.findById(USER_COMPANY_A)).thenReturn(Optional.of(user));

        Long observedTenantInsideTask = service.executeInValidatedTenantContext(COMPANY_A, USER_COMPANY_A, () -> {
            assertThat(TenantContextHolder.getTenantId()).isEqualTo(COMPANY_A);
            assertThat(TenantContextHolder.getContext().getUserId()).isEqualTo(USER_COMPANY_A);
            return TenantContextHolder.getTenantId();
        });

        assertThat(observedTenantInsideTask).isEqualTo(COMPANY_A);
        assertThat(TenantContextHolder.getTenantId()).isNull();
        verify(databaseTenantContextManager).bindDatabaseTenantContext(COMPANY_A, USER_COMPANY_A, false);
        verify(databaseTenantContextManager).clearDatabaseTenantContext();
    }

    @Test
    @DisplayName("Group D.2: validateBackgroundEventTenantPayload blocks spoofed event payload (REF-TENANT-002 / REF-TENANT-005)")
    void shouldBlockSpoofedBackgroundEventTenantPayload() {
        when(submissionRepository.findByIdAndCompanyId(9004L, COMPANY_A)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.validateBackgroundEventTenantPayload(COMPANY_A, null, 9004L))
                .isInstanceOf(ReferralAccessDeniedException.class);
    }

    // =========================================================================
    // TEST GROUP E: Overview, Ownership Matrix & Boundary Simulation
    // =========================================================================

    @Test
    @DisplayName("Group E.1: Overview and Ownership Matrix accurately classify 5 tenant-scoped and 3 platform tables")
    void shouldReturnAccurateIsolationOverviewAndOwnershipMatrix() {
        ReferralDatabaseSecurityStatusDto mockDbSec = ReferralDatabaseSecurityStatusDto.builder()
                .databaseProductName("PostgreSQL 16")
                .postgresqlEngineDetected(true)
                .rlsProtectedTablesCount(5)
                .rlsPoliciesDefinedCount(8)
                .compositeForeignKeysCount(4)
                .build();
        when(databaseTenantContextManager.inspectDatabaseSecurityStatus()).thenReturn(mockDbSec);

        ReferralTenantIsolationOverviewDto overview = service.getIsolationOverview();
        assertThat(overview.getStatus()).isEqualTo("ENFORCED");
        assertThat(overview.getTotalTablesAudited()).isEqualTo(8);
        assertThat(overview.getTenantScopedTablesCount()).isEqualTo(5);
        assertThat(overview.getPlatformGlobalTablesCount()).isEqualTo(3);
        assertThat(overview.getCompositeForeignKeysCount()).isEqualTo(4);
        assertThat(overview.getRlsPoliciesCount()).isEqualTo(8);

        List<ReferralTableOwnershipDto> matrix = service.getTableOwnershipMatrix();
        assertThat(matrix).hasSize(8);
        assertThat(matrix.stream().filter(ReferralTableOwnershipDto::isRlsEnabled).count()).isEqualTo(5);
    }

    @Test
    @DisplayName("Group E.2: simulateIsolationBoundary accurately simulates all cross-tenant and intra-tenant scenarios")
    void shouldSimulateAllBoundaryScenarios() {
        Authentication auth = createAuth(USER_COMPANY_A, Role.ADMIN);

        for (String scenario : List.of(
                "CROSS_TENANT_IDOR_READ",
                "UNVERIFIED_HEADER_SPOOF",
                "CROSS_TENANT_CAMPAIGN_JOB_LINK",
                "MIXED_TENANT_BULK_OPERATION",
                "TENANT_REASSIGNMENT_ATTEMPT",
                "BACKGROUND_EVENT_SPOOF",
                "MISSING_TENANT_CONTEXT_FAIL_CLOSED"
        )) {
            ReferralTenantIsolationSimulationResultDto res = service.simulateIsolationBoundary(
                    auth,
                    ReferralTenantIsolationSimulationRequest.builder()
                            .scenarioType(scenario)
                            .actorCompanyId(COMPANY_A)
                            .targetCompanyId(COMPANY_B)
                            .targetResourceId(9001L)
                            .build()
            );
            assertThat(res.isBlocked()).as("Scenario %s should be blocked", scenario).isTrue();
            assertThat(res.isAllowed()).isFalse();
        }

        ReferralTenantIsolationSimulationResultDto sameTenant = service.simulateIsolationBoundary(
                auth,
                ReferralTenantIsolationSimulationRequest.builder()
                        .scenarioType("AUTHORIZED_SAME_TENANT_ACCESS")
                        .actorCompanyId(COMPANY_A)
                        .targetCompanyId(COMPANY_A)
                        .targetResourceId(9001L)
                        .build()
        );
        assertThat(sameTenant.isBlocked()).isFalse();
        assertThat(sameTenant.isAllowed()).isTrue();
        assertThat(sameTenant.getHttpStatus()).isEqualTo(200);
    }
}
