package com.hyrrapp.modules.referral.recovery.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.entity.*;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.repository.*;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.dto.ReferralCampaignDto;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import com.hyrrapp.modules.referral.funding.repository.CompanyReferralFundingAccountRepository;
import com.hyrrapp.modules.referral.funding.service.CompanyReferralFundingService;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.recovery.dto.*;
import com.hyrrapp.modules.referral.recovery.entity.CampaignBudgetRecoveryEntity;
import com.hyrrapp.modules.referral.recovery.enums.CampaignRecoveryStatus;
import com.hyrrapp.modules.referral.recovery.enums.CancellationReasonCode;
import com.hyrrapp.modules.referral.recovery.enums.SuspensionReasonCode;
import com.hyrrapp.modules.referral.recovery.repository.CampaignBudgetRecoveryRepository;
import com.hyrrapp.modules.referral.recovery.service.impl.CampaignSuspensionAndRecoveryServiceImpl;
import com.hyrrapp.modules.referral.repository.ReferralCampaignLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 44: Campaign Suspension, Cancellation & Unused Budget Recovery Tests")
class CampaignSuspensionAndRecoveryServiceTest {

    @Mock
    private ReferralCampaignRepository campaignRepository;
    @Mock
    private CampaignReferralBudgetRepository budgetRepository;
    @Mock
    private CampaignBountyReservationRepository reservationRepository;
    @Mock
    private CampaignBudgetAllocationRepository allocationRepository;
    @Mock
    private CampaignBudgetRecoveryRepository recoveryRepository;
    @Mock
    private CompanyReferralFundingAccountRepository fundingAccountRepository;
    @Mock
    private CompanyReferralFundingService companyFundingService;
    @Mock
    private CampaignBudgetAuditLogRepository auditLogRepository;
    @Mock
    private ReferralCampaignLifecycleHistoryRepository lifecycleHistoryRepository;
    @Mock
    private CurrencyPrecisionService currencyPrecisionService;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private DomainEventPublisher domainEventPublisher;
    @Mock
    private UserRepository userRepository;
    @Mock
    private Authentication authentication;

    @InjectMocks
    private CampaignSuspensionAndRecoveryServiceImpl service;

    private final Long companyId = 100L;
    private final Long campaignId = 200L;

    @BeforeEach
    void setUp() {
        lenient().when(authentication.isAuthenticated()).thenReturn(true);
        lenient().when(authentication.getName()).thenReturn("admin@company.com");
        User user = new User();
        user.setId(1L);
        lenient().when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(user));

        CompanyMember member = CompanyMember.builder()
                .companyId(companyId)
                .userId(1L)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyId, 1L)).thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("1. Successfully suspend an active campaign and halt budget operations")
    void testSuspendCampaign_Success() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .campaignCode("CAMP-200")
                .name("Senior Java Engineers")
                .status(ReferralCampaignStatus.ACTIVE)
                .currency("USD")
                .startDate(LocalDateTime.now().minusDays(10))
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(300L)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(new BigDecimal("500.00"))
                .availableBudget(new BigDecimal("3500.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));
        when(campaignRepository.save(any(ReferralCampaignEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));

        SuspendCampaignRequest request = SuspendCampaignRequest.builder()
                .reasonCode(SuspensionReasonCode.ADMINISTRATIVE_HOLD)
                .reason("Temporarily suspending campaign pending hiring policy review")
                .build();

        ReferralCampaignDto result = service.suspendCampaign(companyId, campaignId, request, authentication);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ReferralCampaignStatus.SUSPENDED);
        assertThat(result.getSuspendedAt()).isNotNull();
        assertThat(budget.getStatus()).isEqualTo(CampaignBudgetStatus.SUSPENDED);

        verify(lifecycleHistoryRepository).save(any());
        verify(auditLogRepository).save(any());
        verify(domainEventPublisher).publish(any());
    }

    @Test
    @DisplayName("2. Suspending a terminal (CANCELLED) campaign is rejected")
    void testSuspendCampaign_TerminalRejected() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.CANCELLED)
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));

        SuspendCampaignRequest request = SuspendCampaignRequest.builder()
                .reason("Test suspension")
                .build();

        assertThatThrownBy(() -> service.suspendCampaign(companyId, campaignId, request, authentication))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot suspend campaign in terminal status");
    }

    @Test
    @DisplayName("3. Successfully resume a suspended campaign after validating company funding")
    void testResumeCampaign_Success() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.SUSPENDED)
                .currency("USD")
                .endDate(LocalDateTime.now().plusDays(30))
                .build();

        CompanyReferralFundingAccountEntity fundingAccount = CompanyReferralFundingAccountEntity.builder()
                .companyId(companyId)
                .currency("USD")
                .availableBalance(new BigDecimal("10000.00"))
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .availableBudget(new BigDecimal("3500.00"))
                .status(CampaignBudgetStatus.SUSPENDED)
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));
        when(campaignRepository.save(any(ReferralCampaignEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(fundingAccountRepository.findByCompanyIdAndCurrency(companyId, "USD")).thenReturn(Optional.of(fundingAccount));
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));

        ResumeCampaignRequest request = ResumeCampaignRequest.builder().notes("Resuming operations").build();
        ReferralCampaignDto result = service.resumeCampaign(companyId, campaignId, request, authentication);

        assertThat(result.getStatus()).isEqualTo(ReferralCampaignStatus.ACTIVE);
        assertThat(budget.getStatus()).isEqualTo(CampaignBudgetStatus.ACTIVE);
    }

    @Test
    @DisplayName("4. Resuming a permanently cancelled campaign is strictly forbidden")
    void testResumeCampaign_CancelledRejected() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.CANCELLED)
                .currency("USD")
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));

        assertThatThrownBy(() -> service.resumeCampaign(companyId, campaignId, new ResumeCampaignRequest(), authentication))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only SUSPENDED or PAUSED campaigns may be resumed");
    }

    @Test
    @DisplayName("5. Cancel campaign: releases uncommitted reservations while preserving valid earned rewards")
    void testCancelCampaign_ReservationDisposition() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.ACTIVE)
                .currency("USD")
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(300L)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("2000.00"))
                .consumedAmount(new BigDecimal("1000.00"))
                .availableBudget(new BigDecimal("2000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        // 1 uncommitted reservation (eligible for release)
        CampaignBountyReservationEntity uncommittedRes = CampaignBountyReservationEntity.builder()
                .id(501L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budget(budget)
                .rewardObligationReference("OBL-SPECULATIVE-001")
                .reservedAmount(new BigDecimal("1000.00"))
                .remainingReservedAmount(new BigDecimal("1000.00"))
                .status(BountyReservationStatus.RESERVED)
                .build();

        // 1 earned obligation reservation (must be preserved!)
        CampaignBountyReservationEntity earnedRes = CampaignBountyReservationEntity.builder()
                .id(502L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budget(budget)
                .rewardObligationReference("OBL-HIRE-VERIFIED-002")
                .reservedAmount(new BigDecimal("1000.00"))
                .remainingReservedAmount(new BigDecimal("1000.00"))
                .status(BountyReservationStatus.RESERVED)
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));
        when(campaignRepository.save(any(ReferralCampaignEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(budgetRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(reservationRepository.findByCompanyIdAndCampaignId(companyId, campaignId))
                .thenReturn(List.of(uncommittedRes, earnedRes));

        CancelCampaignRequest request = CancelCampaignRequest.builder()
                .reasonCode(CancellationReasonCode.POSITION_CLOSED)
                .reason("Position successfully filled via external transfer")
                .releaseUncommittedReservations(true)
                .build();

        CampaignCancellationStatusDto result = service.cancelCampaign(companyId, campaignId, request, authentication);

        assertThat(result.getStatus()).isEqualTo(ReferralCampaignStatus.CANCELLED);
        // Uncommitted reservation released: budget reserved dropped from 2000 to 1000, available increased from 2000 to 3000
        assertThat(budget.getReservedAmount()).isEqualByComparingTo("1000.00");
        assertThat(budget.getAvailableBudget()).isEqualByComparingTo("3000.00");
        assertThat(uncommittedRes.getStatus()).isEqualTo(BountyReservationStatus.RELEASED);
        // Earned reservation remains preserved
        assertThat(earnedRes.getStatus()).isEqualTo(BountyReservationStatus.RESERVED);
        assertThat(result.getReleasedReservationCount()).isEqualTo(1);
        assertThat(result.getPreservedReservationCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("6. Recoverable budget: accurately derives eligible unused amount only for cancelled or closed campaign")
    void testGetRecoverableBudget_OnlyWhenCancelledOrClosed() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.ACTIVE)
                .currency("USD")
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(new BigDecimal("1000.00"))
                .availableBudget(new BigDecimal("3000.00"))
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));
        when(budgetRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));

        // When ACTIVE, not eligible for budget recovery sweep
        RecoverableBudgetDto activeResult = service.getRecoverableBudget(companyId, campaignId, authentication);
        assertThat(activeResult.isEligibleForRecovery()).isFalse();
        assertThat(activeResult.getRecoverableAmount()).isEqualByComparingTo("0.00");

        // When CANCELLED, available budget is eligible for recovery
        campaign.setStatus(ReferralCampaignStatus.CANCELLED);
        RecoverableBudgetDto cancelledResult = service.getRecoverableBudget(companyId, campaignId, authentication);
        assertThat(cancelledResult.isEligibleForRecovery()).isTrue();
        assertThat(cancelledResult.getRecoverableAmount()).isEqualByComparingTo("3000.00");
    }

    @Test
    @DisplayName("7. Recover unused budget: updates campaign allocation and returns funds to company available balance")
    void testRecoverUnusedBudget_Success() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.CANCELLED)
                .currency("USD")
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(300L)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(new BigDecimal("1000.00"))
                .availableBudget(new BigDecimal("3000.00"))
                .recoveredAmount(BigDecimal.ZERO)
                .status(CampaignBudgetStatus.CANCELLED)
                .build();

        CompanyReferralFundingAccountEntity fundingAccount = CompanyReferralFundingAccountEntity.builder()
                .id(400L)
                .companyId(companyId)
                .currency("USD")
                .totalFundedBalance(new BigDecimal("10000.00"))
                .reservedBalance(new BigDecimal("5000.00"))
                .availableBalance(new BigDecimal("5000.00"))
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(budgetRepository.save(any(CampaignReferralBudgetEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(fundingAccountRepository.findWithLockByCompanyIdAndCurrency(companyId, "USD")).thenReturn(Optional.of(fundingAccount));
        when(fundingAccountRepository.findByCompanyIdAndCurrency(companyId, "USD")).thenReturn(Optional.of(fundingAccount));
        when(currencyPrecisionService.roundToCurrencyPrecision(any(), eq("USD"), any())).thenAnswer(i -> i.getArgument(0));
        when(recoveryRepository.save(any())).thenAnswer(i -> {
            CampaignBudgetRecoveryEntity entity = i.getArgument(0);
            entity.setId(999L);
            return entity;
        });

        // Recover $2000 of the available $3000
        RecoverUnusedBudgetRequest request = RecoverUnusedBudgetRequest.builder()
                .amount(new BigDecimal("2000.00"))
                .notes("Recovering unused allocation after campaign cancellation")
                .build();

        CampaignBudgetRecoveryDto recoveryDto = service.recoverUnusedBudget(companyId, campaignId, request, authentication);

        assertThat(recoveryDto).isNotNull();
        assertThat(recoveryDto.getRecoveredAmount()).isEqualByComparingTo("2000.00");

        // Campaign allocation decreased: 5000 -> 3000; available: 3000 -> 1000
        assertThat(budget.getAllocatedBudget()).isEqualByComparingTo("3000.00");
        assertThat(budget.getAvailableBudget()).isEqualByComparingTo("1000.00");
        assertThat(budget.getRecoveredAmount()).isEqualByComparingTo("2000.00");
        assertThat(budget.getRecoveryStatus()).isEqualTo(CampaignRecoveryStatus.PARTIALLY_RECOVERED);

        // Company funding released: companyFundingService.releaseReservation called with $2000
        verify(companyFundingService).releaseReservation(companyId, "USD", new BigDecimal("2000.00"), "Unused budget recovered from Campaign " + campaignId);
        verify(allocationRepository).save(any());
        verify(recoveryRepository).save(any());
        verify(auditLogRepository).save(any());
        verify(domainEventPublisher).publish(any());
    }

    @Test
    @DisplayName("8. Recovery amount exceeding available budget is rejected")
    void testRecoverUnusedBudget_ExceedsAvailable() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .status(ReferralCampaignStatus.CANCELLED)
                .currency("USD")
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .availableBudget(new BigDecimal("1000.00"))
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(currencyPrecisionService.roundToCurrencyPrecision(any(), eq("USD"), any())).thenAnswer(i -> i.getArgument(0));

        RecoverUnusedBudgetRequest request = RecoverUnusedBudgetRequest.builder()
                .amount(new BigDecimal("2500.00"))
                .build();

        assertThatThrownBy(() -> service.recoverUnusedBudget(companyId, campaignId, request, authentication))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exceeds available uncommitted budget");
    }

    @Test
    @DisplayName("9. Multi-tenant security: cross-company campaign action is rejected")
    void testCrossTenantSecurity_AccessDenied() {
        when(companyMemberRepository.findByCompanyIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.suspendCampaign(999L, campaignId, SuspendCampaignRequest.builder().reason("Unauthorized").build(), authentication))
                .isInstanceOf(AccessDeniedException.class);
    }
}

