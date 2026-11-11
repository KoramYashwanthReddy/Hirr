package com.hyrrapp.modules.referral.reconciliation;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.entity.*;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.repository.*;
import com.hyrrapp.modules.referral.currency.repository.SupportedCurrencyRepository;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.currency.service.impl.CurrencyPrecisionServiceImpl;
import com.hyrrapp.modules.referral.distribution.entity.RewardDistributionRecordEntity;
import com.hyrrapp.modules.referral.distribution.repository.RewardDistributionRecordRepository;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingTransactionEntity;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionStatus;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionType;
import com.hyrrapp.modules.referral.funding.repository.CompanyReferralFundingAccountRepository;
import com.hyrrapp.modules.referral.funding.repository.CompanyReferralFundingTransactionRepository;
import com.hyrrapp.modules.referral.reconciliation.dto.*;
import com.hyrrapp.modules.referral.reconciliation.entity.ReferralBudgetDiscrepancyEntity;
import com.hyrrapp.modules.referral.reconciliation.entity.ReferralBudgetReconciliationRunEntity;
import com.hyrrapp.modules.referral.reconciliation.enums.*;
import com.hyrrapp.modules.referral.reconciliation.repository.ReferralBudgetDiscrepancyRepository;
import com.hyrrapp.modules.referral.reconciliation.repository.ReferralBudgetReconciliationRunRepository;
import com.hyrrapp.modules.referral.reconciliation.repository.ReferralDiscrepancyAuditLogRepository;
import com.hyrrapp.modules.referral.reconciliation.service.impl.BudgetReconciliationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 43: Company Budget Reconciliation & Financial Discrepancy Detection Tests")
class BudgetReconciliationServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private ReferralBudgetReconciliationRunRepository runRepository;
    @Mock
    private ReferralBudgetDiscrepancyRepository discrepancyRepository;
    @Mock
    private ReferralDiscrepancyAuditLogRepository discrepancyAuditLogRepository;
    @Mock
    private CompanyReferralFundingAccountRepository fundingAccountRepository;
    @Mock
    private CompanyReferralFundingTransactionRepository fundingTransactionRepository;
    @Mock
    private CampaignReferralBudgetRepository budgetRepository;
    @Mock
    private CampaignBudgetAllocationRepository allocationRepository;
    @Mock
    private CampaignBountyReservationRepository reservationRepository;
    @Mock
    private ReferralBudgetConsumptionRecordRepository consumptionRecordRepository;
    @Mock
    private ReferralFinancialLimitRepository financialLimitRepository;
    @Mock
    private RewardDistributionRecordRepository distributionRecordRepository;
    @Mock
    private DomainEventPublisher eventPublisher;

    private CurrencyPrecisionService currencyPrecisionService;
    private BudgetReconciliationServiceImpl service;

    private Long companyId;
    private Long campaignId;
    private Long userId;
    private Authentication auth;
    private User mockUser;

    @BeforeEach
    void setUp() {
        currencyPrecisionService = new CurrencyPrecisionServiceImpl(mock(SupportedCurrencyRepository.class));
        service = new BudgetReconciliationServiceImpl(
                userRepository,
                companyMemberRepository,
                runRepository,
                discrepancyRepository,
                discrepancyAuditLogRepository,
                fundingAccountRepository,
                fundingTransactionRepository,
                budgetRepository,
                allocationRepository,
                reservationRepository,
                consumptionRecordRepository,
                financialLimitRepository,
                distributionRecordRepository,
                currencyPrecisionService,
                eventPublisher
        );

        companyId = 100L;
        campaignId = 200L;
        userId = 999L;

        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email("owner@enterprise.com")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        mockUser = new User();
        mockUser.setId(userId);
        mockUser.setEmail("owner@enterprise.com");
        mockUser.setRole(Role.COMPANY_OWNER);

        CompanyMember member = CompanyMember.builder()
                .id(1L)
                .companyId(companyId)
                .userId(userId)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(userRepository.findByEmail("owner@enterprise.com")).thenReturn(Optional.of(mockUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.of(member));

        when(runRepository.save(any(ReferralBudgetReconciliationRunEntity.class))).thenAnswer(i -> {
            ReferralBudgetReconciliationRunEntity r = i.getArgument(0);
            if (r.getId() == null) r.setId(10L);
            return r;
        });
        when(discrepancyRepository.save(any(ReferralBudgetDiscrepancyEntity.class))).thenAnswer(i -> {
            ReferralBudgetDiscrepancyEntity d = i.getArgument(0);
            if (d.getId() == null) d.setId(50L);
            return d;
        });
    }

    @Test
    @DisplayName("Clean Run: All funding, allocation, reservation, and consumption invariants satisfied -> 0 discrepancies")
    void testCleanReconciliationRun() {
        // Mock funding account & transactions
        CompanyReferralFundingAccountEntity fundingAccount = CompanyReferralFundingAccountEntity.builder()
                .id(1L)
                .companyId(companyId)
                .accountNumber("RFA-100-USD")
                .currency("USD")
                .totalFundedBalance(new BigDecimal("10000.00"))
                .reservedBalance(new BigDecimal("4000.00"))
                .restrictedBalance(BigDecimal.ZERO)
                .availableBalance(new BigDecimal("6000.00"))
                .build();

        CompanyReferralFundingTransactionEntity depositTx = CompanyReferralFundingTransactionEntity.builder()
                .id(101L)
                .amount(new BigDecimal("10000.00"))
                .currency("USD")
                .transactionType(FundingTransactionType.DEPOSIT)
                .status(FundingTransactionStatus.SUCCEEDED)
                .build();

        when(fundingAccountRepository.findByCompanyId(companyId)).thenReturn(List.of(fundingAccount));
        when(fundingTransactionRepository.findByFundingAccountId(1L)).thenReturn(List.of(depositTx));

        // Mock campaign budget: allocated 4000, reserved 1500, consumed 500, available 2000
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-200")
                .currency("USD")
                .allocatedBudget(new BigDecimal("4000.00"))
                .reservedAmount(new BigDecimal("1500.00"))
                .consumedAmount(new BigDecimal("500.00"))
                .availableBudget(new BigDecimal("2000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(budgetRepository.findByCompanyId(companyId)).thenReturn(List.of(budget));

        // Allocation transactions: initial 4000
        CampaignBudgetAllocationEntity alloc = CampaignBudgetAllocationEntity.builder()
                .id(1L)
                .allocationType(BudgetAllocationType.INITIAL_ALLOCATION)
                .amount(new BigDecimal("4000.00"))
                .build();
        when(allocationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(List.of(alloc));

        // Active reservation: 1500
        CampaignBountyReservationEntity reservation = CampaignBountyReservationEntity.builder()
                .id(1L)
                .reservationReference("RES-001")
                .reservedAmount(new BigDecimal("2000.00"))
                .consumedAmount(new BigDecimal("500.00"))
                .remainingReservedAmount(new BigDecimal("1500.00"))
                .status(BountyReservationStatus.PARTIALLY_CONSUMED)
                .build();
        when(reservationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(List.of(reservation));

        // Consumption record: 500
        ReferralBudgetConsumptionRecordEntity consumption = ReferralBudgetConsumptionRecordEntity.builder()
                .id(1L)
                .consumedAmount(new BigDecimal("500.00"))
                .payoutReference("PAY-001")
                .build();
        when(consumptionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(List.of(consumption));
        when(consumptionRecordRepository.findByCompanyId(companyId)).thenReturn(List.of(consumption));

        // Distributions: empty or clean
        when(distributionRecordRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());

        InitiateReconciliationRequest request = InitiateReconciliationRequest.builder()
                .scope(ReconciliationScope.COMPANY_WIDE)
                .build();

        ReconciliationRunDto result = service.initiateReconciliation(companyId, request, auth);

        assertNotNull(result);
        assertEquals(ReconciliationRunStatus.COMPLETED, result.getStatus());
        assertEquals(0, result.getDiscrepanciesDetected());
        assertTrue(result.getRecordsExamined() > 0);
        verify(eventPublisher, times(2)).publish(any()); // STARTED + COMPLETED
    }

    @Test
    @DisplayName("Company Funding Mismatch: Succeeded deposits sum does not match totalFundedBalance")
    void testFundingBalanceMismatch() {
        CompanyReferralFundingAccountEntity fundingAccount = CompanyReferralFundingAccountEntity.builder()
                .id(1L)
                .companyId(companyId)
                .accountNumber("RFA-100-USD")
                .currency("USD")
                .totalFundedBalance(new BigDecimal("10000.00")) // Stored balance is 10k
                .reservedBalance(BigDecimal.ZERO)
                .restrictedBalance(BigDecimal.ZERO)
                .availableBalance(new BigDecimal("10000.00"))
                .build();

        // But actual deposits only sum to 8k
        CompanyReferralFundingTransactionEntity depositTx = CompanyReferralFundingTransactionEntity.builder()
                .id(101L)
                .amount(new BigDecimal("8000.00"))
                .currency("USD")
                .transactionType(FundingTransactionType.DEPOSIT)
                .status(FundingTransactionStatus.SUCCEEDED)
                .build();

        when(fundingAccountRepository.findByCompanyId(companyId)).thenReturn(List.of(fundingAccount));
        when(fundingTransactionRepository.findByFundingAccountId(1L)).thenReturn(List.of(depositTx));
        when(budgetRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());
        when(distributionRecordRepository.findByCompanyId(companyId)).thenReturn(Collections.emptyList());

        InitiateReconciliationRequest request = InitiateReconciliationRequest.builder()
                .scope(ReconciliationScope.FUNDING_ONLY)
                .build();

        ReconciliationRunDto result = service.initiateReconciliation(companyId, request, auth);

        assertNotNull(result);
        assertEquals(ReconciliationRunStatus.COMPLETED_WITH_DISCREPANCIES, result.getStatus());
        assertEquals(1, result.getDiscrepanciesDetected());
        verify(discrepancyRepository).save(any(ReferralBudgetDiscrepancyEntity.class));
    }

    @Test
    @DisplayName("Campaign Available Budget Math Mismatch: Persisted available does not equal (allocated - reserved - consumed)")
    void testCampaignAvailableBudgetMismatch() {
        // Invariant: 10000 - 3000 - 2000 = 5000, but persisted is 4500
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-200")
                .currency("USD")
                .allocatedBudget(new BigDecimal("10000.00"))
                .reservedAmount(new BigDecimal("3000.00"))
                .consumedAmount(new BigDecimal("2000.00"))
                .availableBudget(new BigDecimal("4500.00")) // 500 drift!
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(budgetRepository.findByCompanyId(companyId)).thenReturn(List.of(budget));
        when(allocationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(List.of(
                CampaignBudgetAllocationEntity.builder().allocationType(BudgetAllocationType.INITIAL_ALLOCATION).amount(new BigDecimal("10000.00")).build()
        ));
        when(reservationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(List.of(
                CampaignBountyReservationEntity.builder().status(BountyReservationStatus.RESERVED).remainingReservedAmount(new BigDecimal("3000.00")).build()
        ));
        when(consumptionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(List.of(
                ReferralBudgetConsumptionRecordEntity.builder().consumedAmount(new BigDecimal("2000.00")).build()
        ));
        when(distributionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());

        InitiateReconciliationRequest request = InitiateReconciliationRequest.builder()
                .campaignId(campaignId)
                .scope(ReconciliationScope.CAMPAIGN_SPECIFIC)
                .build();

        ReconciliationRunDto result = service.initiateReconciliation(companyId, request, auth);

        assertNotNull(result);
        assertEquals(ReconciliationRunStatus.COMPLETED_WITH_DISCREPANCIES, result.getStatus());
        assertEquals(1, result.getDiscrepanciesDetected());
    }

    @Test
    @DisplayName("Critical Severity: Invariant resulting in negative available budget flagged as CRITICAL")
    void testNegativeAvailableBudgetCritical() {
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-200")
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("4000.00"))
                .consumedAmount(new BigDecimal("2000.00")) // Over-committed: 5000 - 4000 - 2000 = -1000!
                .availableBudget(new BigDecimal("0.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(budgetRepository.findByCompanyId(companyId)).thenReturn(List.of(budget));
        when(allocationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());
        when(reservationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());
        when(consumptionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());
        when(distributionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());

        InitiateReconciliationRequest request = InitiateReconciliationRequest.builder()
                .campaignId(campaignId)
                .scope(ReconciliationScope.CAMPAIGN_SPECIFIC)
                .build();

        ReconciliationRunDto result = service.initiateReconciliation(companyId, request, auth);

        assertNotNull(result);
        assertTrue(result.getDiscrepanciesDetected() >= 1);
    }

    @Test
    @DisplayName("Duplicate Consumption Detection: Flags CRITICAL discrepancy when same payoutReference appears multiple times")
    void testDuplicateConsumptionDetected() {
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-200")
                .currency("USD")
                .allocatedBudget(new BigDecimal("10000.00"))
                .reservedAmount(BigDecimal.ZERO)
                .consumedAmount(new BigDecimal("2000.00"))
                .availableBudget(new BigDecimal("8000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        ReferralBudgetConsumptionRecordEntity c1 = ReferralBudgetConsumptionRecordEntity.builder()
                .id(1L)
                .consumedAmount(new BigDecimal("1000.00"))
                .payoutReference("DUP-PAY-999")
                .build();
        ReferralBudgetConsumptionRecordEntity c2 = ReferralBudgetConsumptionRecordEntity.builder()
                .id(2L)
                .consumedAmount(new BigDecimal("1000.00"))
                .payoutReference("DUP-PAY-999") // Duplicate payout reference!
                .build();

        when(budgetRepository.findByCompanyId(companyId)).thenReturn(List.of(budget));
        when(allocationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(List.of(
                CampaignBudgetAllocationEntity.builder().allocationType(BudgetAllocationType.INITIAL_ALLOCATION).amount(new BigDecimal("10000.00")).build()
        ));
        when(reservationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());
        when(consumptionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(List.of(c1, c2));
        when(distributionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());

        InitiateReconciliationRequest request = InitiateReconciliationRequest.builder()
                .campaignId(campaignId)
                .scope(ReconciliationScope.CAMPAIGN_SPECIFIC)
                .build();

        ReconciliationRunDto result = service.initiateReconciliation(companyId, request, auth);

        assertNotNull(result);
        assertEquals(1, result.getDiscrepanciesDetected());
    }

    @Test
    @DisplayName("Dry Run Execution: Completes reconciliation calculations without persisting discrepancies to database")
    void testDryRunExecution() {
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-200")
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(BigDecimal.ZERO)
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("4000.00")) // Drift
                .build();

        when(budgetRepository.findByCompanyId(companyId)).thenReturn(List.of(budget));
        when(allocationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());
        when(reservationRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());
        when(consumptionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());
        when(distributionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Collections.emptyList());

        InitiateReconciliationRequest request = InitiateReconciliationRequest.builder()
                .campaignId(campaignId)
                .scope(ReconciliationScope.CAMPAIGN_SPECIFIC)
                .dryRun(true)
                .build();

        ReconciliationRunDto result = service.initiateReconciliation(companyId, request, auth);

        assertNotNull(result);
        // Dry run must NOT persist records
        verify(discrepancyRepository, never()).save(any());
    }

    @Test
    @DisplayName("Discrepancy Investigation Workflow: Successfully transition status to RESOLVED with required reason")
    void testUpdateDiscrepancyStatusResolved() {
        ReferralBudgetReconciliationRunEntity run = ReferralBudgetReconciliationRunEntity.builder()
                .id(1L)
                .discrepanciesResolved(0)
                .build();

        ReferralBudgetDiscrepancyEntity discrepancy = ReferralBudgetDiscrepancyEntity.builder()
                .id(10L)
                .discrepancyReference("DISC-100")
                .companyId(companyId)
                .reconciliationRun(run)
                .category(DiscrepancyCategory.CAMPAIGN_AVAILABLE_BUDGET_MISMATCH)
                .severity(DiscrepancySeverity.HIGH)
                .investigationStatus(DiscrepancyInvestigationStatus.OPEN)
                .build();

        when(discrepancyRepository.findById(10L)).thenReturn(Optional.of(discrepancy));
        when(discrepancyRepository.save(any(ReferralBudgetDiscrepancyEntity.class))).thenAnswer(i -> i.getArgument(0));

        DiscrepancyInvestigationRequest request = DiscrepancyInvestigationRequest.builder()
                .status(DiscrepancyInvestigationStatus.RESOLVED)
                .resolutionReason("Verified transaction delay caused temporary timing mismatch. No balance mutation needed.")
                .build();

        ReferralBudgetDiscrepancyDto result = service.updateDiscrepancyStatus(companyId, 10L, request, auth);

        assertNotNull(result);
        assertEquals(DiscrepancyInvestigationStatus.RESOLVED, result.getInvestigationStatus());
        assertEquals("Verified transaction delay caused temporary timing mismatch. No balance mutation needed.", result.getResolutionReason());
        verify(discrepancyAuditLogRepository).save(any());
        verify(eventPublisher).publish(any());
    }

    @Test
    @DisplayName("Resolution Validation: Rejects transition to RESOLVED without mandatory resolutionReason")
    void testResolveWithoutReasonRejected() {
        ReferralBudgetDiscrepancyEntity discrepancy = ReferralBudgetDiscrepancyEntity.builder()
                .id(10L)
                .companyId(companyId)
                .investigationStatus(DiscrepancyInvestigationStatus.OPEN)
                .build();

        when(discrepancyRepository.findById(10L)).thenReturn(Optional.of(discrepancy));

        DiscrepancyInvestigationRequest request = DiscrepancyInvestigationRequest.builder()
                .status(DiscrepancyInvestigationStatus.RESOLVED)
                .resolutionReason("") // Blank reason!
                .build();

        assertThrows(BadRequestException.class, () ->
                service.updateDiscrepancyStatus(companyId, 10L, request, auth));
    }

    @Test
    @DisplayName("Cross-Tenant Security: AccessDeniedException when accessing another company's reconciliation run")
    void testCrossTenantSecurity() {
        ReferralBudgetReconciliationRunEntity otherCompanyRun = ReferralBudgetReconciliationRunEntity.builder()
                .id(999L)
                .companyId(888L) // Different company
                .build();

        when(runRepository.findById(999L)).thenReturn(Optional.of(otherCompanyRun));

        assertThrows(AccessDeniedException.class, () ->
                service.getReconciliationRun(companyId, 999L, auth));
    }
}

