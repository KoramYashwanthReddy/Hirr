package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.security.ReferralSecurityEvaluator;
import com.hyrrapp.modules.referral.service.impl.ReferralAuthorizationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 05: Referral Authorization Service & SpEL Evaluator Unit Tests")
class ReferralAuthorizationServiceTest {

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyRepository companyRepository;

    private ReferralAuthorizationServiceImpl authorizationService;
    private ReferralSecurityEvaluator securityEvaluator;

    @BeforeEach
    void setUp() {
        authorizationService = new ReferralAuthorizationServiceImpl(companyMemberRepository, companyRepository);
        securityEvaluator = new ReferralSecurityEvaluator(authorizationService);
    }

    private Authentication createAuth(Long userId, Role platformRole, String... extraRoles) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + platformRole.name()));
        for (String r : extraRoles) {
            authorities.add(new SimpleGrantedAuthority(r.startsWith("ROLE_") ? r : "ROLE_" + r));
        }
        UserPrincipal principal = new UserPrincipal(
                userId,
                "user" + userId + "@hyrrapp.com",
                "hashed_pw",
                "Test",
                "User",
                platformRole,
                true,
                authorities
        );
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    private void mockActiveCompanyAndMember(Long companyId, Long userId, CompanyRole companyRole) {
        Company company = new Company();
        company.setId(companyId);
        company.setStatus("VERIFIED");
        company.setDeleted(false);
        lenient().when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        CompanyMember member = new CompanyMember();
        member.setCompany(company);
        member.setRole(companyRole);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("Should return complete permission matrix overview with 23 permissions and 9 role mappings")
    void shouldReturnCompleteMatrixOverview() {
        ReferralPermissionMatrixOverviewDto overview = authorizationService.getMatrixOverview();

        assertThat(overview.getStatus()).isEqualTo("ENFORCED");
        assertThat(overview.getTotalPermissions()).isEqualTo(23);
        assertThat(overview.getTotalPlatformRoles()).isEqualTo(4);
        assertThat(overview.getTotalCompanyRoles()).isEqualTo(5);
        assertThat(overview.getTotalMappedRoles()).isEqualTo(9);
        assertThat(overview.isFinancialDisbursementLocked()).isTrue();
        assertThat(authorizationService.getPermissionDefinitions(null, null)).hasSize(23);
        assertThat(authorizationService.getRolePermissionMappings()).hasSize(9);
    }

    @Test
    @DisplayName("Platform vs Company Boundary: COMPANY_OWNER with platform USER role must be denied PLATFORM permissions")
    void shouldDenyCompanyOwnerAttemptingPlatformPermission() {
        Authentication companyOwnerAuth = createAuth(20L, Role.USER, "ROLE_COMPANY_OWNER");

        boolean canManagePlatformAdmin = authorizationService.hasPermission(
                companyOwnerAuth, ReferralPermission.REFERRAL_ADMINISTRATION_MANAGE);
        boolean canValidateSchema = authorizationService.hasPermission(
                companyOwnerAuth, ReferralPermission.REFERRAL_SCHEMA_VALIDATE);

        assertThat(canManagePlatformAdmin).isFalse();
        assertThat(canValidateSchema).isFalse();

        // Meanwhile, platform ADMIN is allowed
        Authentication adminAuth = createAuth(1L, Role.ADMIN);
        assertThat(authorizationService.hasPermission(
                adminAuth, ReferralPermission.REFERRAL_ADMINISTRATION_MANAGE)).isTrue();
    }

    @Test
    @DisplayName("Multi-Company Isolation: Active COMPANY_ADMIN in Company 101 is allowed in 101 but denied in Company 202")
    void shouldEnforceMultiCompanyIsolation() {
        Long userId = 55L;
        Authentication auth = createAuth(userId, Role.USER, "ROLE_COMPANY_ADMIN");

        mockActiveCompanyAndMember(101L, userId, CompanyRole.COMPANY_ADMIN);

        Company company202 = new Company();
        company202.setId(202L);
        company202.setStatus("VERIFIED");
        company202.setDeleted(false);
        lenient().when(companyRepository.findById(202L)).thenReturn(Optional.of(company202));
        when(companyMemberRepository.findByCompanyIdAndUserId(202L, userId)).thenReturn(Optional.empty());

        // Allowed in Company 101
        assertThat(authorizationService.hasCompanyPermission(
                auth, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, 101L)).isTrue();

        // Denied in Company 202
        assertThat(authorizationService.hasCompanyPermission(
                auth, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, 202L)).isFalse();

        assertThatThrownBy(() -> authorizationService.requireCompanyPermission(
                auth, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, 202L))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("target company ID 202");
    }

    @Test
    @DisplayName("Least-Privilege Company Roles: Verify RECRUITER, HIRING_MANAGER, and INTERVIEWER boundaries")
    void shouldEnforceLeastPrivilegeCompanyRoles() {
        Long companyId = 101L;

        // 1. RECRUITER: Can manage campaigns and evaluate pipeline, CANNOT manage policy
        Authentication recruiter = createAuth(101L, Role.USER, "ROLE_RECRUITER");
        mockActiveCompanyAndMember(companyId, 101L, CompanyRole.RECRUITER);
        assertThat(authorizationService.hasCompanyPermission(recruiter, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, companyId)).isTrue();
        assertThat(authorizationService.hasCompanyPermission(recruiter, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE, companyId)).isTrue();
        assertThat(authorizationService.hasCompanyPermission(recruiter, ReferralPermission.REFERRAL_POLICY_MANAGE, companyId)).isFalse();

        // 2. HIRING_MANAGER: Can evaluate pipeline, CANNOT manage campaigns or manage policy
        Authentication hiringManager = createAuth(102L, Role.USER, "ROLE_HIRING_MANAGER");
        mockActiveCompanyAndMember(companyId, 102L, CompanyRole.HIRING_MANAGER);
        assertThat(authorizationService.hasCompanyPermission(hiringManager, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE, companyId)).isTrue();
        assertThat(authorizationService.hasCompanyPermission(hiringManager, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE, companyId)).isFalse();
        assertThat(authorizationService.hasCompanyPermission(hiringManager, ReferralPermission.REFERRAL_POLICY_MANAGE, companyId)).isFalse();

        // 3. INTERVIEWER: Can view company pipeline, CANNOT evaluate/transition pipeline or manage campaigns
        Authentication interviewer = createAuth(103L, Role.USER, "ROLE_INTERVIEWER");
        mockActiveCompanyAndMember(companyId, 103L, CompanyRole.INTERVIEWER);
        assertThat(authorizationService.hasCompanyPermission(interviewer, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, companyId)).isTrue();
        assertThat(authorizationService.hasCompanyPermission(interviewer, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE, companyId)).isFalse();
        assertThat(authorizationService.hasCompanyPermission(interviewer, ReferralPermission.REFERRAL_REWARD_COMPANY_READ, companyId)).isFalse();
    }

    @Test
    @DisplayName("Suspended Company or Inactive Membership: Should deny company permissions")
    void shouldDenyWhenMembershipInactiveOrCompanySuspended() {
        Long companyId = 303L;
        Long userId = 77L;
        Authentication auth = createAuth(userId, Role.USER, "ROLE_COMPANY_OWNER");

        Company suspendedCompany = new Company();
        suspendedCompany.setId(companyId);
        suspendedCompany.setStatus("SUSPENDED");
        suspendedCompany.setDeleted(false);

        CompanyMember member = new CompanyMember();
        member.setCompany(suspendedCompany);
        member.setRole(CompanyRole.COMPANY_OWNER);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId))
                .thenReturn(Optional.of(member));

        assertThat(authorizationService.hasCompanyPermission(
                auth, ReferralPermission.REFERRAL_POLICY_MANAGE, companyId)).isFalse();
    }

    @Test
    @DisplayName("Personal Resource Ownership: Standard user can access own referral but not another user's referral")
    void shouldEnforcePersonalResourceOwnership() {
        Authentication userA = createAuth(500L, Role.USER);

        // User 500 accessing own resource (ownerId = 500) -> Allowed
        assertThat(authorizationService.hasPersonalPermission(
                userA, ReferralPermission.REFERRAL_SUBMISSION_OWN_READ, 500L, null)).isTrue();

        // User 500 accessing User 600's resource without company oversight -> Denied
        assertThat(authorizationService.hasPersonalPermission(
                userA, ReferralPermission.REFERRAL_SUBMISSION_OWN_READ, 600L, null)).isFalse();

        // Active RECRUITER in Company 101 inspecting User 600's referral in Company 101 -> Allowed
        Authentication recruiter = createAuth(501L, Role.USER, "ROLE_RECRUITER");
        mockActiveCompanyAndMember(101L, 501L, CompanyRole.RECRUITER);
        assertThat(authorizationService.hasPersonalPermission(
                recruiter, ReferralPermission.REFERRAL_SUBMISSION_OWN_READ, 600L, 101L)).isTrue();
    }

    @Test
    @DisplayName("Financial Disbursement Lock: REFERRAL_FINANCIAL_DISBURSE must be denied by default for all roles including SUPER_ADMIN")
    void shouldDenyFinancialDisbursementByDefault() {
        Authentication superAdmin = createAuth(1L, Role.SUPER_ADMIN);

        assertThat(authorizationService.hasPermission(
                superAdmin, ReferralPermission.REFERRAL_FINANCIAL_DISBURSE)).isFalse();

        assertThatThrownBy(() -> authorizationService.requirePermission(
                superAdmin, ReferralPermission.REFERRAL_FINANCIAL_DISBURSE))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("locked by default");
    }

    @Test
    @DisplayName("SpEL Evaluator (@referralSecurity) methods should accurately delegate to ReferralAuthorizationService")
    void shouldEvaluateViaSpelSecurityEvaluator() {
        Authentication recruiter = createAuth(88L, Role.USER, "ROLE_RECRUITER");
        mockActiveCompanyAndMember(101L, 88L, CompanyRole.RECRUITER);

        assertThat(securityEvaluator.hasCompanyPermission(recruiter, "REFERRAL_CAMPAIGN_MANAGE", 101L)).isTrue();
        assertThat(securityEvaluator.hasPermission(recruiter, "REFERRAL_ADMINISTRATION_MANAGE")).isFalse();
        assertThat(securityEvaluator.hasPersonalPermission(recruiter, "REFERRAL_SUBMISSION_OWN_READ", 88L, null)).isTrue();
        assertThat(securityEvaluator.isPlatformAdmin(recruiter)).isFalse();
    }

    @Test
    @DisplayName("Diagnostic evaluateAccess should accurately evaluate simulated role, membership, ownership, and financial lock scenarios")
    void shouldEvaluateSimulatedAccessScenarios() {
        Authentication admin = createAuth(1L, Role.ADMIN);

        // Scenario 1: COMPANY_OWNER attempting PLATFORM permission -> Denied
        ReferralAccessEvaluationResultDto escalationResult = authorizationService.evaluateAccess(
                admin,
                ReferralAccessEvaluationRequest.builder()
                        .permission("REFERRAL_ADMINISTRATION_MANAGE")
                        .simulatedRole("COMPANY_OWNER")
                        .companyId(101L)
                        .simulatedActiveMembership(true)
                        .build()
        );
        assertThat(escalationResult.isAllowed()).isFalse();
        assertThat(escalationResult.getErrorCode()).isEqualTo("REFERRAL_TENANT_ACCESS_DENIED");

        // Scenario 2: Financial disbursement lock -> Denied
        ReferralAccessEvaluationResultDto financialLockResult = authorizationService.evaluateAccess(
                admin,
                ReferralAccessEvaluationRequest.builder()
                        .permission("REFERRAL_FINANCIAL_DISBURSE")
                        .simulatedRole("SUPER_ADMIN")
                        .companyId(101L)
                        .build()
        );
        assertThat(financialLockResult.isAllowed()).isFalse();
        assertThat(financialLockResult.getErrorCode()).isEqualTo("REFERRAL_POLICY_VIOLATION");
    }
}
