package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.credits.enums.WalletProvisioningSource;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditWalletServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HirrCreditWalletServiceTest {

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @InjectMocks
    private HirrCreditWalletServiceImpl walletService;

    private Authentication superAdminAuth;
    private Authentication companyOwnerAuth;
    private Authentication user77Auth;
    private Authentication user88Auth;

    @BeforeEach
    void setUp() {
        UserPrincipal superAdminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hirrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(
                superAdminPrincipal, null, superAdminPrincipal.getAuthorities()
        );

        UserPrincipal companyOwnerPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("owner@company100.com")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();
        companyOwnerAuth = new UsernamePasswordAuthenticationToken(
                companyOwnerPrincipal, null, companyOwnerPrincipal.getAuthorities()
        );

        UserPrincipal user77Principal = UserPrincipal.builder()
                .id(77L)
                .email("user77@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        user77Auth = new UsernamePasswordAuthenticationToken(
                user77Principal, null, user77Principal.getAuthorities()
        );

        UserPrincipal user88Principal = UserPrincipal.builder()
                .id(88L)
                .email("user88@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        user88Auth = new UsernamePasswordAuthenticationToken(
                user88Principal, null, user88Principal.getAuthorities()
        );
    }

    @Test
    @DisplayName("Section 16.1 & 16.3: Individual wallet provisioning creates zero-balance ACTIVE wallet, is idempotent, handles concurrent races, and preserves identity when user profile changes")
    void shouldProvisionIndividualWalletIdempotentlyAndHandleConcurrencySafely() {
        User activeUser = User.builder()
                .id(77L)
                .firstName("Aarav")
                .lastName("Sharma")
                .email("user77@hirrapp.com")
                .active(true)
                .deleted(false)
                .build();

        when(userRepository.findById(77L)).thenReturn(Optional.of(activeUser));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 77L))
                .thenReturn(Optional.empty());
        when(accountPositionRepository.save(any(HirrCreditAccountPositionEntity.class))).thenAnswer(inv -> {
            HirrCreditAccountPositionEntity entity = inv.getArgument(0);
            entity.setId(501L);
            return entity;
        });

        HirrCreditWalletSummaryDto created = walletService.provisionIndividualWallet(
                77L, WalletProvisioningSource.USER_REGISTRATION, user77Auth
        );

        assertThat(created.getWalletId()).isEqualTo(501L);
        assertThat(created.getWalletReference()).startsWith("HCA-USR-77-");
        assertThat(created.getOwnerType()).isEqualTo(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT);
        assertThat(created.getOwnerUserId()).isEqualTo(77L);
        assertThat(created.getCompanyId()).isNull();
        assertThat(created.getWalletStatus()).isEqualTo(HirrCreditWalletStatus.ACTIVE);
        assertThat(created.getRewardUnitType()).isEqualTo(RewardUnitType.HIRR_CREDITS);
        // Wallet creation NEVER awards credits automatically
        assertThat(created.getAvailableCredits()).isEqualByComparingTo("0.00");
        assertThat(created.getPendingCredits()).isEqualByComparingTo("0.00");
        assertThat(created.getReservedCredits()).isEqualByComparingTo("0.00");
        assertThat(created.isIdempotentReplay()).isFalse();
        verify(auditLogRepository).save(any(HirrCreditDomainAuditLogEntity.class));

        // Verify wallet identity stability when user changes email/name and idempotent replay
        activeUser.setEmail("new.email77@hirrapp.com");
        activeUser.setName("Aarav K. Sharma");
        HirrCreditAccountPositionEntity persisted = HirrCreditAccountPositionEntity.builder()
                .id(501L)
                .accountReference(created.getWalletReference())
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(BigDecimal.ZERO.setScale(2))
                .pendingCredits(BigDecimal.ZERO.setScale(2))
                .reservedCredits(BigDecimal.ZERO.setScale(2))
                .build();

        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 77L))
                .thenReturn(Optional.of(persisted));

        HirrCreditWalletSummaryDto replay = walletService.provisionIndividualWallet(
                77L, WalletProvisioningSource.ON_DEMAND, user77Auth
        );
        assertThat(replay.getWalletReference()).isEqualTo(created.getWalletReference());
        assertThat(replay.isIdempotentReplay()).isTrue();

        // Simulate concurrent creation race (DataIntegrityViolationException on save) for user 88
        User user88 = User.builder().id(88L).email("user88@hirrapp.com").active(true).deleted(false).build();
        when(userRepository.findById(88L)).thenReturn(Optional.of(user88));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 88L))
                .thenReturn(Optional.empty());
        when(accountPositionRepository.save(any(HirrCreditAccountPositionEntity.class)))
                .thenThrow(new DataIntegrityViolationException("uk_hirr_cred_acct_pos_indiv"));
        HirrCreditAccountPositionEntity concurrentWinner = HirrCreditAccountPositionEntity.builder()
                .id(502L)
                .accountReference("HCA-USR-88-RACE01")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(88L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(BigDecimal.ZERO.setScale(2))
                .pendingCredits(BigDecimal.ZERO.setScale(2))
                .reservedCredits(BigDecimal.ZERO.setScale(2))
                .build();
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 88L))
                .thenReturn(Optional.of(concurrentWinner));

        HirrCreditWalletSummaryDto concurrentResolved = walletService.provisionIndividualWallet(
                88L, WalletProvisioningSource.ON_DEMAND, user88Auth
        );
        assertThat(concurrentResolved.getWalletReference()).isEqualTo("HCA-USR-88-RACE01");
        assertThat(concurrentResolved.isIdempotentReplay()).isTrue();
    }

    @Test
    @DisplayName("Section 16.1 & 16.5: Company wallet provisioning enforces company verification (status=VERIFIED), prevents user-owner conflation, and respects company membership roles")
    void shouldEnforceCompanyVerificationAndMembershipForCompanyWallets() {
        Long companyId = 100L;

        CompanyMember activeOwnerMembership = CompanyMember.builder()
                .id(1L)
                .companyId(companyId)
                .userId(10L)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, 10L))
                .thenReturn(Optional.of(activeOwnerMembership));

        // 1. Unverified company cannot provision a company wallet
        Company unverifiedCompany = Company.builder()
                .id(companyId)
                .name("Acme Corp")
                .status("ACTIVE")
                .verification("UNVERIFIED")
                .deleted(false)
                .build();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(unverifiedCompany));

        assertThatThrownBy(() -> walletService.provisionCompanyWallet(
                companyId, WalletProvisioningSource.COMPANY_VERIFICATION, companyOwnerAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("must complete verification (status=VERIFIED)");

        // 2. Verified company provisions a company-owned wallet (ownerUserId == null)
        Company verifiedCompany = Company.builder()
                .id(companyId)
                .name("Acme Corp")
                .status("ACTIVE")
                .verification("VERIFIED")
                .deleted(false)
                .build();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(verifiedCompany));
        when(accountPositionRepository.findWithLockByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.empty());
        when(accountPositionRepository.save(any(HirrCreditAccountPositionEntity.class))).thenAnswer(inv -> {
            HirrCreditAccountPositionEntity entity = inv.getArgument(0);
            entity.setId(601L);
            return entity;
        });

        HirrCreditWalletSummaryDto companyWallet = walletService.provisionCompanyWallet(
                companyId, WalletProvisioningSource.COMPANY_VERIFICATION, companyOwnerAuth
        );

        assertThat(companyWallet.getOwnerType()).isEqualTo(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT);
        assertThat(companyWallet.getCompanyId()).isEqualTo(companyId);
        assertThat(companyWallet.getOwnerUserId()).isNull(); // Owned by company, never by creator/admin
        assertThat(companyWallet.getAvailableCredits()).isEqualByComparingTo("0.00");

        // 3. Reject ProvisionCreditWalletRequest that conflates companyId and ownerUserId
        ProvisionCreditWalletRequest conflatedReq = ProvisionCreditWalletRequest.builder()
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .ownerUserId(10L)
                .build();
        assertThatThrownBy(() -> walletService.provisionWallet(conflatedReq, companyOwnerAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("must not specify an individual ownerUserId");
    }

    @Test
    @DisplayName("Section 16.1 & 16.3: Wallet lifecycle state transitions enforce ACTIVE <-> SUSPENDED -> CLOSED rules, block closure with active reservations, and preserve historical references")
    void shouldEnforceWalletLifecycleTransitionsAndPreserveHistoricalReferencesOnClosure() {
        HirrCreditAccountPositionEntity wallet = HirrCreditAccountPositionEntity.builder()
                .id(701L)
                .accountReference("HCA-USR-77-LIFE01")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("400.00"))
                .pendingCredits(new BigDecimal("100.00"))
                .reservedCredits(new BigDecimal("50.00")) // Active reservation present
                .redeemedCredits(new BigDecimal("250.00"))
                .lastTransactionReference("CTX-HIST-999")
                .frozenForFraud(false)
                .build();

        when(accountPositionRepository.findWithLockByAccountReference("HCA-USR-77-LIFE01"))
                .thenReturn(Optional.of(wallet));
        when(accountPositionRepository.findByAccountReference("HCA-USR-77-LIFE01"))
                .thenReturn(Optional.of(wallet));
        when(accountPositionRepository.save(any(HirrCreditAccountPositionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. ACTIVE -> SUSPENDED
        HirrCreditWalletSummaryDto suspended = walletService.transitionWalletStatus(
                "HCA-USR-77-LIFE01",
                TransitionCreditWalletStatusRequest.builder()
                        .targetStatus(HirrCreditWalletStatus.SUSPENDED)
                        .reason("Compliance review hold")
                        .build(),
                superAdminAuth
        );
        assertThat(suspended.getWalletStatus()).isEqualTo(HirrCreditWalletStatus.SUSPENDED);
        assertThat(suspended.isEligibleForCreditOperations()).isFalse();

        // 2. Write operation on SUSPENDED wallet is blocked, but read-only inspection succeeds
        assertThatThrownBy(() -> walletService.validateWalletForCreditOperation(
                "HCA-USR-77-LIFE01", HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 77L, null, true, superAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("cannot participate in credit issuance or redemption");

        HirrCreditWalletSummaryDto readOnlyInspected = walletService.validateWalletForCreditOperation(
                "HCA-USR-77-LIFE01", HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 77L, null, false, superAdminAuth
        );
        assertThat(readOnlyInspected.getLastTransactionReference()).isEqualTo("CTX-HIST-999");

        // 3. Closure blocked while reservedCredits > 0.00
        assertThatThrownBy(() -> walletService.transitionWalletStatus(
                "HCA-USR-77-LIFE01",
                TransitionCreditWalletStatusRequest.builder()
                        .targetStatus(HirrCreditWalletStatus.CLOSED)
                        .reason("Attempt closure with active reservation")
                        .build(),
                superAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("reservedCredits (50.00) > 0.00");

        // 4. Release reservation, then transition SUSPENDED -> CLOSED
        wallet.setReservedCredits(BigDecimal.ZERO.setScale(2));
        HirrCreditWalletSummaryDto closed = walletService.transitionWalletStatus(
                "HCA-USR-77-LIFE01",
                TransitionCreditWalletStatusRequest.builder()
                        .targetStatus(HirrCreditWalletStatus.CLOSED)
                        .reason("Account closure requested and reservations settled")
                        .build(),
                superAdminAuth
        );
        assertThat(closed.getWalletStatus()).isEqualTo(HirrCreditWalletStatus.CLOSED);
        assertThat(closed.getClosedAt()).isNotNull();
        // Historical balances & transaction reference preserved intact
        assertThat(closed.getAvailableCredits()).isEqualByComparingTo("400.00");
        assertThat(closed.getRedeemedCredits()).isEqualByComparingTo("250.00");
        assertThat(closed.getLastTransactionReference()).isEqualTo("CTX-HIST-999");

        // 5. Terminal CLOSED wallet cannot transition back to ACTIVE
        assertThatThrownBy(() -> walletService.transitionWalletStatus(
                "HCA-USR-77-LIFE01",
                TransitionCreditWalletStatusRequest.builder()
                        .targetStatus(HirrCreditWalletStatus.ACTIVE)
                        .reason("Attempt reopen closed wallet")
                        .build(),
                superAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Invalid wallet lifecycle state transition from CLOSED to ACTIVE");
    }

    @Test
    @DisplayName("Section 16.4: Security & Tenant Isolation block cross-user access, unauthorized company members, and non-admin platform wallet access")
    void shouldEnforceOwnershipAndTenantIsolationAcrossAllWalletTypes() {
        // 1. User 77 cannot access User 88's individual wallet
        assertThatThrownBy(() -> walletService.getIndividualWallet(88L, user77Auth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("cannot access another individual user's Hirr Credits wallet");

        // 2. Company member with INTERVIEWER role or SUSPENDED status cannot access company wallet
        Company activeCompany = Company.builder()
                .id(100L)
                .name("Acme")
                .status("ACTIVE")
                .verification("VERIFIED")
                .deleted(false)
                .build();
        when(companyRepository.findById(100L)).thenReturn(Optional.of(activeCompany));

        CompanyMember interviewerMember = CompanyMember.builder()
                .companyId(100L)
                .userId(77L)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 77L))
                .thenReturn(Optional.of(interviewerMember));

        assertThatThrownBy(() -> walletService.getCompanyWallet(100L, user77Auth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("not authorized to view company Hirr Credits wallet");

        // 3. Ordinary user or company owner cannot provision or view PLATFORM_PROMOTIONAL_SOURCE wallet
        assertThatThrownBy(() -> walletService.provisionPlatformPromotionalWallet(
                "PLATFORM_PROMO_PRIMARY", "PROMO", "Unauthorized attempt", companyOwnerAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Only SUPER_ADMIN or ADMIN");

        HirrCreditAccountPositionEntity platformWallet = HirrCreditAccountPositionEntity.builder()
                .id(900L)
                .accountReference("HCA-PLT-PROMO-001")
                .accountType(HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE)
                .platformWalletCode("PLATFORM_PROMO_PRIMARY")
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .build();
        when(accountPositionRepository.findByAccountReference("HCA-PLT-PROMO-001"))
                .thenReturn(Optional.of(platformWallet));

        assertThatThrownBy(() -> walletService.getWalletByReference("HCA-PLT-PROMO-001", companyOwnerAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("restricted to authorized platform administrators");

        // Super Admin can access the platform wallet
        HirrCreditWalletSummaryDto adminFetched = walletService.getWalletByReference("HCA-PLT-PROMO-001", superAdminAuth);
        assertThat(adminFetched.getPlatformWalletCode()).isEqualTo("PLATFORM_PROMO_PRIMARY");
    }

    @Test
    @DisplayName("Section 16.5: Controlled existing-account backfill provisions zero-balance wallets for eligible owners and skips existing wallets")
    void shouldBackfillEligibleIndividualAndVerifiedCompanyWalletsSafely() {
        User u1WithWallet = User.builder().id(101L).email("u101@hirrapp.com").active(true).deleted(false).build();
        User u2NeedsWallet = User.builder().id(102L).email("u102@hirrapp.com").active(true).deleted(false).build();

        when(userRepository.findByActiveTrue(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(u1WithWallet, u2NeedsWallet)));
        when(accountPositionRepository.existsByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 101L))
                .thenReturn(true);
        when(accountPositionRepository.existsByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 102L))
                .thenReturn(false);

        Company c1VerifiedNeedsWallet = Company.builder()
                .id(201L)
                .name("Verified Co")
                .status("ACTIVE")
                .verification("VERIFIED")
                .deleted(false)
                .build();
        when(companyRepository.findEligibleRecommendationCompanies())
                .thenReturn(List.of(c1VerifiedNeedsWallet));
        when(accountPositionRepository.existsByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, 201L))
                .thenReturn(false);

        WalletBackfillResultDto result = walletService.backfillEligibleWallets(
                BackfillCreditWalletsRequest.builder()
                        .backfillIndividualUsers(true)
                        .backfillVerifiedCompanies(true)
                        .batchSize(50)
                        .reason("Module 60 controlled backfill")
                        .build(),
                superAdminAuth
        );

        assertThat(result.getUsersExaminedCount()).isEqualTo(2);
        assertThat(result.getIndividualWalletsCreatedCount()).isEqualTo(1);
        assertThat(result.getIndividualWalletsSkippedCount()).isEqualTo(1);
        assertThat(result.getCompaniesExaminedCount()).isEqualTo(1);
        assertThat(result.getCompanyWalletsCreatedCount()).isEqualTo(1);
        verify(accountPositionRepository, times(2)).save(any(HirrCreditAccountPositionEntity.class));
        verify(auditLogRepository).save(any(HirrCreditDomainAuditLogEntity.class));
    }
}

