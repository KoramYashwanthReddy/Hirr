package com.hyrrapp.modules.referral.testing.module98;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.referral.credits.dto.CreditReconciliationFindingDto;
import com.hyrrapp.modules.referral.credits.dto.ExecuteCreditReconciliationRequest;
import com.hyrrapp.modules.referral.credits.dto.ResolveCreditReconciliationFindingRequest;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditReconciliationFindingEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.*;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditRedemptionRecoveryAndReconciliationServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Module 98: Security, Tenant Isolation & Access Control Test Suite for Reconciliation.
 * Verifies cross-tenant barriers, role-based controls, and authorization checks.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 98: Reconciliation Security & Tenant Isolation Suite")
public class ReferralReconciliationSecurityAndTenantIsolationTest {

    @Mock
    private HirrCreditRedemptionRecoveryCaseRepository recoveryCaseRepository;
    @Mock
    private HirrCreditReconciliationRunRepository reconciliationRunRepository;
    @Mock
    private HirrCreditReconciliationFindingRepository reconciliationFindingRepository;
    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;
    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private HirrCreditReservationRepository reservationRepository;
    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;
    @Mock
    private HirrCreditSubscriptionRedemptionRepository subscriptionRedemptionRepository;
    @Mock
    private HirrCreditAddonRedemptionRepository addonRedemptionRepository;
    @Mock
    private HirrCreditResumeOperationRepository resumeOperationRepository;
    @Mock
    private HirrCreditRecruitmentFeatureRedemptionRepository recruitmentRedemptionRepository;
    @Mock
    private HirrCreditLedgerService ledgerService;
    @Mock
    private HirrCreditReservationService reservationService;
    @Mock
    private HirrCreditSubscriptionRedemptionService subscriptionRedemptionService;
    @Mock
    private HirrCreditAddonRedemptionService addonRedemptionService;
    @Mock
    private HirrCreditResumeOperationService resumeOperationService;
    @Mock
    private HirrCreditRecruitmentFeatureService recruitmentFeatureService;
    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private AddonPurchaseRepository addonPurchaseRepository;
    @Mock
    private ResumeProcessingJobRepository resumeProcessingJobRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private JobPromotionRepository jobPromotionRepository;
    @Mock
    private ReferralCampaignRepository referralCampaignRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private HirrCreditRedemptionRecoveryAndReconciliationServiceImpl reconciliationService;

    private Authentication superAdminAuth;
    private Authentication companyAOwnerAuth;
    private Authentication regularUserAuth;

    private final Long companyAId = 500L;
    private final Long companyBId = 600L;
    private final Long userAId = 77L;
    private final Long regularUserId = 888L;

    @BeforeEach
    void setUp() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirr.com")
                .role(Role.SUPER_ADMIN)
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        UserPrincipal companyOwnerPrincipal = UserPrincipal.builder()
                .id(userAId)
                .email("owner@companya.com")
                .role(Role.COMPANY_ADMIN)
                .build();
        companyAOwnerAuth = new UsernamePasswordAuthenticationToken(companyOwnerPrincipal, null, companyOwnerPrincipal.getAuthorities());

        UserPrincipal userPrincipal = UserPrincipal.builder()
                .id(regularUserId)
                .email("user@normal.com")
                .role(Role.USER)
                .build();
        regularUserAuth = new UsernamePasswordAuthenticationToken(userPrincipal, null, userPrincipal.getAuthorities());

        // Company A membership active
        CompanyMember memberA = CompanyMember.builder()
                .id(1L)
                .companyId(companyAId)
                .userId(userAId)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyAId, userAId))
                .thenReturn(Optional.of(memberA));

        // Company B membership NOT present for userA
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyBId, userAId))
                .thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("Tenant Isolation: Company Owner cannot run reconciliation for a foreign tenant")
    void testCompanyOwnerCannotReconcileForeignCompany() {
        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(companyBId) // Targeting Company B!
                .build();

        assertThatThrownBy(() -> reconciliationService.executeReconciliationRun(req, companyAOwnerAuth))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("company #600");
    }

    @Test
    @DisplayName("Role Security: Regular user cannot run platform-wide reconciliation")
    void testRegularUserCannotRunPlatformWideReconciliation() {
        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(null) // Platform-wide
                .ownerUserId(null)
                .build();

        assertThatThrownBy(() -> reconciliationService.executeReconciliationRun(req, regularUserAuth))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Platform-wide credit reconciliation requires");
    }

    @Test
    @DisplayName("Tenant Isolation: Company Owner cannot list findings for another company")
    void testCompanyOwnerCannotListForeignCompanyFindings() {
        assertThatThrownBy(() -> reconciliationService.listReconciliationFindings(
                companyBId, null, null, PageRequest.of(0, 10), companyAOwnerAuth))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("Tenant Isolation: Company Owner cannot resolve reconciliation finding belonging to another company")
    void testCompanyOwnerCannotResolveForeignFinding() {
        HirrCreditReconciliationFindingEntity foreignFinding = HirrCreditReconciliationFindingEntity.builder()
                .id(502L)
                .findingReference("CFIND-502")
                .companyId(companyBId) // Company B finding
                .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                .category(CreditReconciliationCategory.REWARD_AND_LEDGER)
                .discrepancyType("WALLET_LEDGER_BALANCE_MISMATCH")
                .build();

        lenient().when(reconciliationFindingRepository.findWithLockByFindingReference("CFIND-502"))
                .thenReturn(Optional.of(foreignFinding));

        ResolveCreditReconciliationFindingRequest resolveReq = ResolveCreditReconciliationFindingRequest.builder()
                .resolutionAction("MARK_MANUALLY_RESOLVED")
                .resolutionNotes("Unauthorized resolution attempt")
                .build();

        assertThatThrownBy(() -> reconciliationService.resolveReconciliationFinding("CFIND-502", resolveReq, companyAOwnerAuth))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("Privilege: Super Admin can access and resolve findings across all tenants")
    void testSuperAdminCanResolveAnyTenantFinding() {
        HirrCreditReconciliationFindingEntity finding = HirrCreditReconciliationFindingEntity.builder()
                .id(503L)
                .findingReference("CFIND-503")
                .companyId(companyBId)
                .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                .category(CreditReconciliationCategory.REWARD_AND_LEDGER)
                .discrepancyType("WALLET_LEDGER_BALANCE_MISMATCH")
                .build();

        when(reconciliationFindingRepository.findWithLockByFindingReference("CFIND-503"))
                .thenReturn(Optional.of(finding));
        when(reconciliationFindingRepository.save(any(HirrCreditReconciliationFindingEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ResolveCreditReconciliationFindingRequest resolveReq = ResolveCreditReconciliationFindingRequest.builder()
                .resolutionAction("MARK_MANUALLY_RESOLVED")
                .resolutionNotes("Super admin manual resolution")
                .build();

        CreditReconciliationFindingDto res = reconciliationService.resolveReconciliationFinding("CFIND-503", resolveReq, superAdminAuth);
        assertThat(res).isNotNull();
        assertThat(res.getResolutionStatus()).isEqualTo(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
    }
}
