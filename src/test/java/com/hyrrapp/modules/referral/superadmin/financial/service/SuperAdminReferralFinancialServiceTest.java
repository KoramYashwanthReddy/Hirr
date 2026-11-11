package com.hyrrapp.modules.referral.superadmin.financial.service;

import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.repository.CampaignReferralBudgetRepository;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditReconciliationFindingEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditReconciliationRunEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReconciliationFindingRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReconciliationRunRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import com.hyrrapp.modules.referral.funding.repository.CompanyReferralFundingAccountRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.superadmin.financial.dto.*;
import com.hyrrapp.modules.referral.superadmin.financial.service.impl.SuperAdminReferralFinancialServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 86: Super Admin Referral Financial Service Tests")
class SuperAdminReferralFinancialServiceTest {

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRecordRepository;

    @Mock
    private CampaignReferralBudgetRepository campaignReferralBudgetRepository;

    @Mock
    private CompanyReferralFundingAccountRepository fundingAccountRepository;

    @Mock
    private HirrCreditReconciliationRunRepository reconciliationRunRepository;

    @Mock
    private HirrCreditReconciliationFindingRepository reconciliationFindingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    private SuperAdminReferralFinancialServiceImpl financialService;

    @BeforeEach
    void setUp() {
        financialService = new SuperAdminReferralFinancialServiceImpl(
                accountPositionRepository,
                ledgerTransactionRepository,
                creditAwardRecordRepository,
                campaignReferralBudgetRepository,
                fundingAccountRepository,
                reconciliationRunRepository,
                reconciliationFindingRepository,
                companyRepository,
                referralCampaignRepository
        );
    }

    @Test
    @DisplayName("getPlatformOverview should aggregate metrics and enforce HC non-monetary currency")
    void testGetPlatformOverview() {
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD))
                .thenReturn(new BigDecimal("150000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION))
                .thenReturn(new BigDecimal("45000.00"));
        when(accountPositionRepository.sumTotalAvailableCredits())
                .thenReturn(new BigDecimal("95000.00"));
        when(accountPositionRepository.sumTotalReservedCredits())
                .thenReturn(new BigDecimal("10000.00"));
        when(accountPositionRepository.sumTotalPendingCredits())
                .thenReturn(new BigDecimal("25000.00"));
        when(campaignReferralBudgetRepository.sumTotalAllocatedBudget())
                .thenReturn(new BigDecimal("300000.00"));
        when(campaignReferralBudgetRepository.sumTotalConsumedBudget())
                .thenReturn(new BigDecimal("45000.00"));
        when(campaignReferralBudgetRepository.sumTotalAvailableBudget())
                .thenReturn(new BigDecimal("245000.00"));

        List<Object[]> rawFunding = Collections.singletonList(new Object[]{"USD", new BigDecimal("50000.00"), new BigDecimal("45000.00"), new BigDecimal("5000.00"), 3});
        when(fundingAccountRepository.sumFundingBalancesGroupedByCurrency()).thenReturn(rawFunding);

        when(reconciliationRunRepository.findFirstByOrderByCreatedAtDesc()).thenReturn(Optional.empty());

        PlatformFinancialOverviewDto overview = financialService.getPlatformOverview("LAST_30_DAYS", null, null);

        assertThat(overview).isNotNull();
        assertThat(overview.getUnit()).isEqualTo("HC");
        assertThat(overview.isMonetary()).isFalse();
        assertThat(overview.getTotalCreditsIssued()).isEqualByComparingTo("150000.00");
        assertThat(overview.getTotalCreditsConsumed()).isEqualByComparingTo("45000.00");
        assertThat(overview.getCurrentAvailableBalance()).isEqualByComparingTo("95000.00");
        assertThat(overview.getCurrentReservedBalance()).isEqualByComparingTo("10000.00");
        assertThat(overview.getOutstandingIssuedExposure()).isEqualByComparingTo("105000.00");
        assertThat(overview.getFundingSummaries()).hasSize(1);
        assertThat(overview.getFundingSummaries().get(0).getCurrency()).isEqualTo("USD");
    }

    @Test
    @DisplayName("getCreditExposureBreakdown should correctly calculate exposure and legal notice")
    void testGetCreditExposureBreakdown() {
        when(accountPositionRepository.sumTotalPendingCredits()).thenReturn(new BigDecimal("12000.00"));
        when(accountPositionRepository.sumTotalAvailableCredits()).thenReturn(new BigDecimal("80000.00"));
        when(accountPositionRepository.sumTotalReservedCredits()).thenReturn(new BigDecimal("20000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION))
                .thenReturn(new BigDecimal("30000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_EXPIRATION))
                .thenReturn(new BigDecimal("2000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REWARD_REVERSAL))
                .thenReturn(new BigDecimal("1000.00"));
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REDEMPTION_REFUND))
                .thenReturn(BigDecimal.ZERO);
        when(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD))
                .thenReturn(new BigDecimal("133000.00"));

        CreditExposureBreakdownDto breakdown = financialService.getCreditExposureBreakdown();

        assertThat(breakdown).isNotNull();
        assertThat(breakdown.getPromisedPendingObligations()).isEqualByComparingTo("12000.00");
        assertThat(breakdown.getIssuedAvailableExposure()).isEqualByComparingTo("80000.00");
        assertThat(breakdown.getIssuedReservedExposure()).isEqualByComparingTo("20000.00");
        assertThat(breakdown.getTotalIssuedExposure()).isEqualByComparingTo("100000.00");
        assertThat(breakdown.getUnit()).isEqualTo("HC");
        assertThat(breakdown.getAccountingNotice()).contains("Hirr Credits (HC) are internal platform utility points");
    }

    @Test
    @DisplayName("getTenantSummaries should return paginated tenant summaries with monetary balance distinction")
    void testGetTenantSummaries() {
        Company company = new Company();
        company.setId(101L);
        company.setName("Acme Corporation");

        Page<Company> companyPage = new PageImpl<>(List.of(company), PageRequest.of(0, 10), 1);
        when(companyRepository.findAll(any(Pageable.class))).thenReturn(companyPage);

        when(accountPositionRepository.sumAvailableCreditsByCompanyId(101L)).thenReturn(new BigDecimal("5000.00"));
        when(accountPositionRepository.sumReservedCreditsByCompanyId(101L)).thenReturn(new BigDecimal("1000.00"));
        when(accountPositionRepository.sumPendingCreditsByCompanyId(101L)).thenReturn(new BigDecimal("2000.00"));
        when(campaignReferralBudgetRepository.sumAllocatedBudgetByCompanyId(101L)).thenReturn(new BigDecimal("20000.00"));
        when(campaignReferralBudgetRepository.sumAvailableBudgetByCompanyId(101L)).thenReturn(new BigDecimal("14000.00"));

        CompanyReferralFundingAccountEntity fundingAccount = CompanyReferralFundingAccountEntity.builder()
                .companyId(101L)
                .availableBalance(new BigDecimal("12500.00"))
                .currency("USD")
                .build();
        when(fundingAccountRepository.findByCompanyId(101L)).thenReturn(List.of(fundingAccount));
        when(reconciliationFindingRepository.countByCompanyIdAndResolutionStatus(101L, CreditReconciliationFindingStatus.OPEN)).thenReturn(0L);

        Page<TenantCreditSummaryDto> summaries = financialService.getTenantSummaries(null, PageRequest.of(0, 10), null, null);

        assertThat(summaries).isNotNull();
        assertThat(summaries.getContent()).hasSize(1);
        TenantCreditSummaryDto dto = summaries.getContent().get(0);
        assertThat(dto.getCompanyId()).isEqualTo(101L);
        assertThat(dto.getCompanyName()).isEqualTo("Acme Corporation");
        assertThat(dto.getCurrentAvailableBalance()).isEqualByComparingTo("5000.00");
        assertThat(dto.getMonetaryFundedBalance()).isEqualByComparingTo("12500.00");
        assertThat(dto.getMonetaryCurrency()).isEqualTo("USD");
        assertThat(dto.getReconciliationStatus()).isEqualTo("RECONCILED");
    }

    @Test
    @DisplayName("executeReadOnlyReconciliation detects wallet discrepancy without mutating balances or ledger")
    void testExecuteReadOnlyReconciliation_DetectsWalletMismatch() {
        HirrCreditReconciliationRunEntity runMock = HirrCreditReconciliationRunEntity.builder()
                .id(1L)
                .runReference("HCRR-TEST-001")
                .runStatus("RUNNING")
                .build();
        when(reconciliationRunRepository.save(any(HirrCreditReconciliationRunEntity.class))).thenReturn(runMock);

        HirrCreditAccountPositionEntity position = HirrCreditAccountPositionEntity.builder()
                .id(201L)
                .accountReference("WALLET-201")
                .companyId(101L)
                .ownerUserId(501L)
                .availableCredits(new BigDecimal("1000.00"))
                .build();

        when(accountPositionRepository.findAll()).thenReturn(List.of(position));
        // Net signed delta is 900, but available is 1000 -> mismatch of 100
        when(ledgerTransactionRepository.sumSignedCreditDeltaByAccountPositionId(201L)).thenReturn(new BigDecimal("900.00"));

        when(creditAwardRecordRepository.findAll()).thenReturn(Collections.emptyList());
        when(campaignReferralBudgetRepository.findAll()).thenReturn(Collections.emptyList());

        ExecuteFinancialReconciliationRequest request = ExecuteFinancialReconciliationRequest.builder()
                .scope("ALL")
                .build();

        FinancialReconciliationRunDto result = financialService.executeReadOnlyReconciliation(request, 999L);

        assertThat(result).isNotNull();

        // Verify findings were saved
        ArgumentCaptor<List<HirrCreditReconciliationFindingEntity>> findingsCaptor = ArgumentCaptor.forClass(List.class);
        verify(reconciliationFindingRepository).saveAll(findingsCaptor.capture());
        List<HirrCreditReconciliationFindingEntity> findings = findingsCaptor.getValue();
        assertThat(findings).hasSize(1);
        HirrCreditReconciliationFindingEntity finding = findings.get(0);
        assertThat(finding.getCategory()).isEqualTo(CreditReconciliationCategory.WALLET_AND_LEDGER);
        assertThat(finding.getDiscrepancyType()).isEqualTo("WALLET_LEDGER_BALANCE_MISMATCH");
        assertThat(finding.getExpectedCredits()).isEqualByComparingTo("900.00");
        assertThat(finding.getActualCredits()).isEqualByComparingTo("1000.00");
        assertThat(finding.getCreditDiscrepancyDelta()).isEqualByComparingTo("100.00");

        // Verify READ-ONLY guarantee: Zero calls to mutate wallet positions or ledger
        verify(accountPositionRepository, never()).save(any());
        verify(ledgerTransactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("executeReadOnlyReconciliation detects campaign budget invariant violation")
    void testExecuteReadOnlyReconciliation_DetectsBudgetViolation() {
        HirrCreditReconciliationRunEntity runMock = HirrCreditReconciliationRunEntity.builder()
                .id(2L)
                .runReference("HCRR-TEST-002")
                .runStatus("RUNNING")
                .build();
        when(reconciliationRunRepository.save(any(HirrCreditReconciliationRunEntity.class))).thenReturn(runMock);

        // Budget invariant: allocated (1000) != reserved (200) + consumed (300) + available (600) -> 1100 != 1000!
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(301L)
                .budgetCode("BUDGET-301")
                .companyId(101L)
                .allocatedBudget(new BigDecimal("1000.00"))
                .reservedAmount(new BigDecimal("200.00"))
                .consumedAmount(new BigDecimal("300.00"))
                .availableBudget(new BigDecimal("600.00")) // Expected is 500, but has 600
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(campaignReferralBudgetRepository.findAll()).thenReturn(List.of(budget));

        ExecuteFinancialReconciliationRequest request = ExecuteFinancialReconciliationRequest.builder()
                .scope("BUDGET_ALLOCATION")
                .build();

        FinancialReconciliationRunDto result = financialService.executeReadOnlyReconciliation(request, 999L);

        assertThat(result).isNotNull();

        ArgumentCaptor<List<HirrCreditReconciliationFindingEntity>> findingsCaptor = ArgumentCaptor.forClass(List.class);
        verify(reconciliationFindingRepository).saveAll(findingsCaptor.capture());
        List<HirrCreditReconciliationFindingEntity> findings = findingsCaptor.getValue();
        assertThat(findings).hasSize(1);
        HirrCreditReconciliationFindingEntity finding = findings.get(0);
        assertThat(finding.getCategory()).isEqualTo(CreditReconciliationCategory.BUDGET_AND_ALLOCATION);
        assertThat(finding.getDiscrepancyType()).isEqualTo("CAMPAIGN_BUDGET_INVARIANT_VIOLATION");
        assertThat(finding.getExpectedCredits()).isEqualByComparingTo("500.00");
        assertThat(finding.getActualCredits()).isEqualByComparingTo("600.00");
        assertThat(finding.getCreditDiscrepancyDelta()).isEqualByComparingTo("100.00");

        // Verify READ-ONLY guarantee: zero mutations on budgets
        verify(campaignReferralBudgetRepository, never()).save(any());
    }

    @Test
    @DisplayName("executeReadOnlyReconciliation detects reward-to-ledger mismatch")
    void testExecuteReadOnlyReconciliation_DetectsRewardMismatch() {
        HirrCreditReconciliationRunEntity runMock = HirrCreditReconciliationRunEntity.builder()
                .id(3L)
                .runReference("HCRR-TEST-003")
                .runStatus("RUNNING")
                .build();
        when(reconciliationRunRepository.save(any(HirrCreditReconciliationRunEntity.class))).thenReturn(runMock);

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(401L)
                .creditAwardReference("AWD-401")
                .companyId(101L)
                .referrerUserId(501L)
                .accountPositionId(201L)
                .creditQuantity(new BigDecimal("500.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .build();

        when(creditAwardRecordRepository.findAll()).thenReturn(List.of(award));
        // Ledger transaction has only 300 HC instead of 500 HC
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(901L)
                .creditAwardId(401L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("300.00"))
                .build();
        when(ledgerTransactionRepository.findByCreditAwardIdOrderByCreatedAtAsc(401L)).thenReturn(List.of(tx));

        ExecuteFinancialReconciliationRequest request = ExecuteFinancialReconciliationRequest.builder()
                .scope("REWARD_LEDGER")
                .build();

        FinancialReconciliationRunDto result = financialService.executeReadOnlyReconciliation(request, 999L);

        assertThat(result).isNotNull();

        ArgumentCaptor<List<HirrCreditReconciliationFindingEntity>> findingsCaptor = ArgumentCaptor.forClass(List.class);
        verify(reconciliationFindingRepository).saveAll(findingsCaptor.capture());
        List<HirrCreditReconciliationFindingEntity> findings = findingsCaptor.getValue();
        assertThat(findings).hasSize(1);
        HirrCreditReconciliationFindingEntity finding = findings.get(0);
        assertThat(finding.getCategory()).isEqualTo(CreditReconciliationCategory.REWARD_AND_LEDGER);
        assertThat(finding.getDiscrepancyType()).isEqualTo("REWARD_LEDGER_QUANTITY_MISMATCH");
        assertThat(finding.getExpectedCredits()).isEqualByComparingTo("500.00");
        assertThat(finding.getActualCredits()).isEqualByComparingTo("300.00");
        assertThat(finding.getCreditDiscrepancyDelta()).isEqualByComparingTo("-200.00");

        // Verify READ-ONLY guarantee: zero award mutations
        verify(creditAwardRecordRepository, never()).save(any());
    }

    @Test
    @DisplayName("getCampaignAllocations maps budgets correctly with campaign and company names")
    void testGetCampaignAllocations() {
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(301L)
                .campaignId(701L)
                .companyId(101L)
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(new BigDecimal("1500.00"))
                .availableBudget(new BigDecimal("2500.00"))
                .currency("HC")
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        Page<CampaignReferralBudgetEntity> page = new PageImpl<>(List.of(budget), PageRequest.of(0, 10), 1);
        when(campaignReferralBudgetRepository.findAll(any(Pageable.class))).thenReturn(page);

        Company company = new Company();
        company.setId(101L);
        company.setName("Alpha Corp");
        when(companyRepository.findById(101L)).thenReturn(Optional.of(company));

        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(701L)
                .name("Senior Java Engineers Campaign")
                .build();
        when(referralCampaignRepository.findById(701L)).thenReturn(Optional.of(campaign));

        Page<CampaignAllocationSummaryDto> result = financialService.getCampaignAllocations(null, PageRequest.of(0, 10));

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        CampaignAllocationSummaryDto dto = result.getContent().get(0);
        assertThat(dto.getCampaignName()).isEqualTo("Senior Java Engineers Campaign");
        assertThat(dto.getCompanyName()).isEqualTo("Alpha Corp");
        assertThat(dto.getAllocatedBudget()).isEqualByComparingTo("5000.00");
        assertThat(dto.getAvailableBudget()).isEqualByComparingTo("2500.00");
    }

    @Test
    @DisplayName("getTransactionDrilldown returns paginated ledger entries")
    void testGetTransactionDrilldown() {
        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(801L)
                .transactionReference("TX-801")
                .accountPositionId(201L)
                .companyId(101L)
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("250.00"))
                .signedCreditDelta(new BigDecimal("250.00"))
                .creditAwardReference("AWD-100")
                .createdAt(LocalDateTime.now())
                .build();

        Page<HirrCreditLedgerTransactionEntity> txPage = new PageImpl<>(List.of(tx), PageRequest.of(0, 10), 1);
        when(ledgerTransactionRepository.findByCompanyIdOrderByCreatedAtDesc(eq(101L), any(Pageable.class)))
                .thenReturn(txPage);

        Page<FinancialDrilldownTransactionDto> result = financialService.getTransactionDrilldown(101L, null, null, PageRequest.of(0, 10));

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        FinancialDrilldownTransactionDto dto = result.getContent().get(0);
        assertThat(dto.getTransactionId()).isEqualTo(801L);
        assertThat(dto.getTransactionReference()).isEqualTo("TX-801");
        assertThat(dto.getQuantity()).isEqualByComparingTo("250.00");
        assertThat(dto.getSignedCreditDelta()).isEqualByComparingTo("250.00");
        assertThat(dto.getStatus()).isEqualTo("COMMITTED");
    }
}

