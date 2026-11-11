package com.hyrrapp.modules.referral.superadmin.financial.service.impl;

import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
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
import com.hyrrapp.modules.referral.superadmin.financial.service.SuperAdminReferralFinancialService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SuperAdminReferralFinancialServiceImpl implements SuperAdminReferralFinancialService {

    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRecordRepository;
    private final CampaignReferralBudgetRepository campaignReferralBudgetRepository;
    private final CompanyReferralFundingAccountRepository fundingAccountRepository;
    private final HirrCreditReconciliationRunRepository reconciliationRunRepository;
    private final HirrCreditReconciliationFindingRepository reconciliationFindingRepository;
    private final CompanyRepository companyRepository;
    private final ReferralCampaignRepository referralCampaignRepository;

    @Override
    @Transactional(readOnly = true)
    public PlatformFinancialOverviewDto getPlatformOverview(String preset, LocalDateTime startDate, LocalDateTime endDate) {
        LocalDateTime[] dates = resolveDateRange(preset, startDate, endDate);
        LocalDateTime from = dates[0];
        LocalDateTime to = dates[1];

        BigDecimal totalIssued = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD));
        BigDecimal periodIssued = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionTypeAndCreatedAtBetween(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD, from, to));

        BigDecimal totalConsumed = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION));
        BigDecimal periodConsumed = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionTypeAndCreatedAtBetween(HirrCreditTransactionType.CREDIT_CONSUMPTION, from, to));

        BigDecimal availableBalance = defaultZero(accountPositionRepository.sumTotalAvailableCredits());
        BigDecimal reservedBalance = defaultZero(accountPositionRepository.sumTotalReservedCredits());
        BigDecimal pendingObligations = defaultZero(accountPositionRepository.sumTotalPendingCredits());

        BigDecimal periodExpired = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionTypeAndCreatedAtBetween(HirrCreditTransactionType.CREDIT_EXPIRATION, from, to));
        BigDecimal periodReversed = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionTypeAndCreatedAtBetween(HirrCreditTransactionType.REWARD_REVERSAL, from, to));
        BigDecimal periodRefunded = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionTypeAndCreatedAtBetween(HirrCreditTransactionType.REDEMPTION_REFUND, from, to));

        BigDecimal outstandingIssuedExposure = availableBalance.add(reservedBalance).setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalCampaignAllocated = defaultZero(campaignReferralBudgetRepository.sumTotalAllocatedBudget());
        BigDecimal totalCampaignConsumed = defaultZero(campaignReferralBudgetRepository.sumTotalConsumedBudget());
        BigDecimal totalCampaignRemaining = defaultZero(campaignReferralBudgetRepository.sumTotalAvailableBudget());

        List<MonetaryFundingSummaryDto> fundingSummaries = getFundingSummariesGrouped();
        FinancialReconciliationSummaryDto latestReconciliation = getLatestReconciliationSummary();

        return PlatformFinancialOverviewDto.builder()
                .totalCreditsIssued(totalIssued)
                .periodCreditsIssued(periodIssued)
                .totalCreditsConsumed(totalConsumed)
                .periodCreditsConsumed(periodConsumed)
                .currentAvailableBalance(availableBalance)
                .currentReservedBalance(reservedBalance)
                .currentPendingObligations(pendingObligations)
                .periodCreditsExpired(periodExpired)
                .periodCreditsReversed(periodReversed)
                .periodCreditsRefunded(periodRefunded)
                .outstandingIssuedExposure(outstandingIssuedExposure)
                .totalCampaignAllocated(totalCampaignAllocated)
                .totalCampaignConsumed(totalCampaignConsumed)
                .totalCampaignRemaining(totalCampaignRemaining)
                .fundingSummaries(fundingSummaries)
                .latestReconciliation(latestReconciliation)
                .unit("HC")
                .monetary(false)
                .startDate(from)
                .endDate(to)
                .preset(preset != null ? preset : "CUSTOM")
                .generatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CreditExposureBreakdownDto getCreditExposureBreakdown() {
        BigDecimal pendingObligations = defaultZero(accountPositionRepository.sumTotalPendingCredits());
        BigDecimal availableExposure = defaultZero(accountPositionRepository.sumTotalAvailableCredits());
        BigDecimal reservedExposure = defaultZero(accountPositionRepository.sumTotalReservedCredits());
        BigDecimal totalIssuedExposure = availableExposure.add(reservedExposure).setScale(2, RoundingMode.HALF_UP);

        BigDecimal historicalConsumed = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION));
        BigDecimal historicalExpired = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.CREDIT_EXPIRATION));
        BigDecimal historicalReversed = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REWARD_REVERSAL));
        BigDecimal historicalRefunded = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REDEMPTION_REFUND));

        BigDecimal netLedgerIssued = defaultZero(ledgerTransactionRepository.sumQuantityByTransactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD));
        BigDecimal unreconciledDelta = totalIssuedExposure.subtract(netLedgerIssued.subtract(historicalConsumed).subtract(historicalExpired).subtract(historicalReversed)).setScale(2, RoundingMode.HALF_UP);

        return CreditExposureBreakdownDto.builder()
                .promisedPendingObligations(pendingObligations)
                .issuedAvailableExposure(availableExposure)
                .issuedReservedExposure(reservedExposure)
                .totalIssuedExposure(totalIssuedExposure)
                .historicalConsumed(historicalConsumed)
                .historicalExpired(historicalExpired)
                .historicalReversed(historicalReversed)
                .historicalRefunded(historicalRefunded)
                .reconciledLedgerBalance(totalIssuedExposure)
                .unreconciledDelta(unreconciledDelta)
                .unit("HC")
                .accountingNotice("Hirr Credits (HC) are internal platform utility points and do not represent a legal cash liability or currency debt. Balances are redeemable strictly for platform services, recruitment boosts, and subscriptions.")
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TenantCreditSummaryDto> getTenantSummaries(String search, Pageable pageable, LocalDateTime startDate, LocalDateTime endDate) {
        LocalDateTime[] dates = resolveDateRange(null, startDate, endDate);
        LocalDateTime from = dates[0];
        LocalDateTime to = dates[1];

        Page<Company> companiesPage;
        if (search != null && !search.trim().isEmpty()) {
            companiesPage = companyRepository.searchCompanies(search.trim(), null, null, null, null, pageable);
        } else {
            companiesPage = companyRepository.findAll(pageable);
        }

        List<TenantCreditSummaryDto> dtoList = companiesPage.getContent().stream()
                .map(c -> buildTenantSummary(c, from, to))
                .collect(Collectors.toList());

        return new PageImpl<>(dtoList, pageable, companiesPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public TenantCreditSummaryDto getTenantDetail(Long companyId, LocalDateTime startDate, LocalDateTime endDate) {
        LocalDateTime[] dates = resolveDateRange(null, startDate, endDate);
        LocalDateTime from = dates[0];
        LocalDateTime to = dates[1];

        Company company = companyRepository.findById(companyId)
                .orElse(null);

        return buildTenantSummary(company != null ? company : createStubCompany(companyId), from, to);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CampaignAllocationSummaryDto> getCampaignAllocations(Long companyId, Pageable pageable) {
        Page<CampaignReferralBudgetEntity> budgetsPage;
        if (companyId != null) {
            budgetsPage = campaignReferralBudgetRepository.findByCompanyId(companyId, pageable);
        } else {
            budgetsPage = campaignReferralBudgetRepository.findAll(pageable);
        }

        Map<Long, String> companyNames = new HashMap<>();
        Map<Long, String> campaignNames = new HashMap<>();

        List<CampaignAllocationSummaryDto> dtoList = budgetsPage.getContent().stream().map(b -> {
            String compName = companyNames.computeIfAbsent(b.getCompanyId(), id -> {
                return companyRepository.findById(id).map(Company::getName).orElse("Tenant #" + id);
            });

            String campName = campaignNames.computeIfAbsent(b.getCampaignId(), id -> {
                return referralCampaignRepository.findById(id).map(ReferralCampaignEntity::getName).orElse("Campaign #" + id);
            });

            return CampaignAllocationSummaryDto.builder()
                    .campaignId(b.getCampaignId())
                    .campaignName(campName)
                    .companyId(b.getCompanyId())
                    .companyName(compName)
                    .allocatedBudget(defaultZero(b.getAllocatedBudget()))
                    .reservedBudget(defaultZero(b.getReservedAmount()))
                    .consumedBudget(defaultZero(b.getConsumedAmount()))
                    .availableBudget(defaultZero(b.getAvailableBudget()))
                    .currency(b.getCurrency() != null ? b.getCurrency() : "HC")
                    .budgetStatus(b.getStatus() != null ? b.getStatus().name() : "ACTIVE")
                    .updatedAt(b.getUpdatedAt() != null ? b.getUpdatedAt() : b.getCreatedAt())
                    .build();
        }).collect(Collectors.toList());

        return new PageImpl<>(dtoList, pageable, budgetsPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialReconciliationSummaryDto getLatestReconciliationSummary() {
        Optional<HirrCreditReconciliationRunEntity> latestRunOpt = reconciliationRunRepository.findFirstByOrderByCreatedAtDesc();

        int openCount = (int) reconciliationFindingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.OPEN);
        int resolvedCount = (int) (reconciliationFindingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED)
                + reconciliationFindingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.AUTO_REPAIRED));
        BigDecimal deltaSum = defaultZero(reconciliationFindingRepository.sumDiscrepancyDeltaByResolutionStatus(CreditReconciliationFindingStatus.OPEN));

        Map<String, Long> findingsByCategory = new HashMap<>();
        for (CreditReconciliationCategory cat : CreditReconciliationCategory.values()) {
            long count = reconciliationFindingRepository.countByCategory(cat);
            if (count > 0) {
                findingsByCategory.put(cat.name(), count);
            }
        }

        FinancialReconciliationSummaryDto.FinancialReconciliationSummaryDtoBuilder builder = FinancialReconciliationSummaryDto.builder()
                .totalFindingsCount(openCount + resolvedCount)
                .openFindingsCount(openCount)
                .resolvedFindingsCount(resolvedCount)
                .totalDiscrepantCreditsDelta(deltaSum)
                .findingsByCategory(findingsByCategory)
                .requiresAttention(openCount > 0);

        if (latestRunOpt.isPresent()) {
            HirrCreditReconciliationRunEntity run = latestRunOpt.get();
            builder.latestRunId(run.getId())
                    .latestRunReference(run.getRunReference())
                    .latestRunStartedAt(run.getStartedAt())
                    .latestRunCompletedAt(run.getCompletedAt())
                    .latestRunStatus(run.getRunStatus())
                    .triggerMode(run.getTriggerMode());
        } else {
            builder.latestRunStatus("NO_RUNS_YET")
                    .triggerMode("NONE");
        }

        return builder.build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FinancialReconciliationRunDto> getReconciliationRuns(Pageable pageable) {
        Page<HirrCreditReconciliationRunEntity> runsPage = reconciliationRunRepository.findAllByOrderByCreatedAtDesc(pageable);
        Map<Long, String> companyNames = new HashMap<>();

        List<FinancialReconciliationRunDto> dtoList = runsPage.getContent().stream().map(run -> {
            String compName = null;
            if (run.getCompanyId() != null) {
                compName = companyNames.computeIfAbsent(run.getCompanyId(), id ->
                        companyRepository.findById(id).map(Company::getName).orElse("Tenant #" + id));
            }

            return FinancialReconciliationRunDto.builder()
                    .id(run.getId())
                    .runReference(run.getRunReference())
                    .triggerMode(run.getTriggerMode())
                    .scopeType(run.getScopeType())
                    .companyId(run.getCompanyId())
                    .companyName(compName)
                    .walletsScanned(run.getWalletsScanned() != null ? run.getWalletsScanned() : 0)
                    .inconsistenciesDetected(run.getInconsistenciesDetected() != null ? run.getInconsistenciesDetected() : 0)
                    .executionStatus(run.getRunStatus())
                    .initiatedByUserId(run.getInitiatedByUserId())
                    .startedAt(run.getStartedAt())
                    .completedAt(run.getCompletedAt())
                    .build();
        }).collect(Collectors.toList());

        return new PageImpl<>(dtoList, pageable, runsPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FinancialReconciliationFindingDto> getReconciliationFindings(
            CreditReconciliationCategory category,
            CreditReconciliationFindingStatus status,
            Long companyId,
            Pageable pageable
    ) {
        Page<HirrCreditReconciliationFindingEntity> findingsPage;
        if (category != null && status != null) {
            findingsPage = reconciliationFindingRepository.findByCategoryAndResolutionStatusOrderByCreatedAtDesc(category, status, pageable);
        } else if (companyId != null) {
            findingsPage = reconciliationFindingRepository.findByCompanyIdOrderByCreatedAtDesc(companyId, pageable);
        } else if (status != null) {
            findingsPage = reconciliationFindingRepository.findByResolutionStatusOrderByCreatedAtDesc(status, pageable);
        } else {
            findingsPage = reconciliationFindingRepository.findAllByOrderByCreatedAtDesc(pageable);
        }

        Map<Long, String> companyNames = new HashMap<>();

        List<FinancialReconciliationFindingDto> dtoList = findingsPage.getContent().stream().map(f -> {
            String compName = null;
            if (f.getCompanyId() != null) {
                compName = companyNames.computeIfAbsent(f.getCompanyId(), id ->
                        companyRepository.findById(id).map(Company::getName).orElse("Tenant #" + id));
            }

            return FinancialReconciliationFindingDto.builder()
                    .id(f.getId())
                    .findingReference(f.getFindingReference())
                    .runId(f.getRunId())
                    .runReference(f.getRunReference())
                    .category(f.getCategory() != null ? f.getCategory().name() : null)
                    .discrepancyType(f.getDiscrepancyType())
                    .severity(f.getSeverity())
                    .status(f.getResolutionStatus() != null ? f.getResolutionStatus().name() : "OPEN")
                    .companyId(f.getCompanyId())
                    .companyName(compName)
                    .accountPositionId(f.getAccountPositionId())
                    .description(f.getDescription())
                    .expectedCredits(f.getExpectedCredits())
                    .actualCredits(f.getActualCredits())
                    .discrepancyDelta(f.getCreditDiscrepancyDelta())
                    .evidenceSummary(f.getEvidenceSummary())
                    .createdAt(f.getCreatedAt())
                    .build();
        }).collect(Collectors.toList());

        return new PageImpl<>(dtoList, pageable, findingsPage.getTotalElements());
    }

    @Override
    @Transactional
    public FinancialReconciliationRunDto executeReadOnlyReconciliation(ExecuteFinancialReconciliationRequest request, Long initiatedByUserId) {
        String scope = (request != null && request.getScope() != null) ? request.getScope().toUpperCase() : "ALL";
        Long filterCompanyId = request != null ? request.getCompanyId() : null;

        String runReference = "HCRR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String idempotencyKey = "REC-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);

        HirrCreditReconciliationRunEntity run = HirrCreditReconciliationRunEntity.builder()
                .runReference(runReference)
                .triggerMode("MANUAL")
                .scopeType(scope)
                .companyId(filterCompanyId)
                .autoRepairEnabled(false) // Strictly read-only: NO balance mutations, NO compensatory entries
                .runStatus("RUNNING")
                .staleThresholdMinutes(15)
                .batchLimit(500)
                .initiatedByUserId(initiatedByUserId)
                .startedAt(LocalDateTime.now())
                .idempotencyKey(idempotencyKey)
                .walletsScanned(0)
                .reservationsScanned(0)
                .redemptionsScanned(0)
                .inconsistenciesDetected(0)
                .autoRepairedCount(0)
                .manualReviewCount(0)
                .failedRepairsCount(0)
                .build();

        run = reconciliationRunRepository.save(run);

        List<HirrCreditReconciliationFindingEntity> findingsToSave = new ArrayList<>();
        int walletsScanned = 0;

        // 1. Wallet-to-Ledger Reconciliation
        if ("ALL".equals(scope) || "WALLET_LEDGER".equals(scope)) {
            List<HirrCreditAccountPositionEntity> positions;
            if (filterCompanyId != null) {
                positions = accountPositionRepository.findByCompanyId(filterCompanyId);
            } else {
                positions = accountPositionRepository.findAll();
            }
            walletsScanned = positions.size();

            for (HirrCreditAccountPositionEntity position : positions) {
                BigDecimal ledgerDeltaSum = defaultZero(ledgerTransactionRepository.sumSignedCreditDeltaByAccountPositionId(position.getId()));
                BigDecimal walletAvailable = defaultZero(position.getAvailableCredits());

                if (ledgerDeltaSum.compareTo(walletAvailable) != 0) {
                    BigDecimal delta = walletAvailable.subtract(ledgerDeltaSum).setScale(2, RoundingMode.HALF_UP);
                    String discKey = "WALLET_LEDGER:" + run.getId() + ":" + position.getId();

                    findingsToSave.add(HirrCreditReconciliationFindingEntity.builder()
                            .findingReference("HCF-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                            .runId(run.getId())
                            .runReference(run.getRunReference())
                            .discrepancyKey(discKey)
                            .category(CreditReconciliationCategory.WALLET_AND_LEDGER)
                            .discrepancyType("WALLET_LEDGER_BALANCE_MISMATCH")
                            .severity("HIGH")
                            .accountPositionId(position.getId())
                            .walletReference(position.getAccountReference())
                            .companyId(position.getCompanyId())
                            .ownerUserId(position.getOwnerUserId())
                            .expectedCredits(ledgerDeltaSum)
                            .actualCredits(walletAvailable)
                            .creditDiscrepancyDelta(delta)
                            .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                            .description(String.format("Wallet position available balance (%s HC) does not match net signed ledger delta (%s HC).", walletAvailable, ledgerDeltaSum))
                            .evidenceSummary(String.format("AccountPosition #%d: available=%s, ledgerSignedDeltaSum=%s, delta=%s", position.getId(), walletAvailable, ledgerDeltaSum, delta))
                            .build());
                }
            }
        }

        // 2. Reward-to-Ledger Reconciliation
        if ("ALL".equals(scope) || "REWARD_LEDGER".equals(scope)) {
            List<ReferralCreditAwardRecordEntity> awards = creditAwardRecordRepository.findAll();
            for (ReferralCreditAwardRecordEntity award : awards) {
                if (filterCompanyId != null && !filterCompanyId.equals(award.getCompanyId())) {
                    continue;
                }
                if (award.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE ||
                        award.getLifecycleState() == CreditRewardLifecycleState.APPROVED) {

                    List<HirrCreditLedgerTransactionEntity> ledgerTxs = ledgerTransactionRepository.findByCreditAwardIdOrderByCreatedAtAsc(award.getId());
                    if (ledgerTxs.isEmpty() && award.getCreditAwardReference() != null) {
                        ledgerTxs = ledgerTransactionRepository.findAll().stream()
                                .filter(t -> award.getCreditAwardReference().equals(t.getCreditAwardReference()))
                                .collect(Collectors.toList());
                    }

                    BigDecimal ledgerAwardQuantity = ledgerTxs.stream()
                            .filter(t -> t.getTransactionType() == HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                            .map(HirrCreditLedgerTransactionEntity::getCreditQuantity)
                            .reduce(BigDecimal.ZERO, BigDecimal::add)
                            .setScale(2, RoundingMode.HALF_UP);

                    BigDecimal expectedQuantity = defaultZero(award.getCreditQuantity());

                    if (ledgerAwardQuantity.compareTo(expectedQuantity) != 0) {
                        BigDecimal delta = ledgerAwardQuantity.subtract(expectedQuantity).setScale(2, RoundingMode.HALF_UP);
                        String discKey = "REWARD_LEDGER:" + run.getId() + ":" + award.getId();

                        findingsToSave.add(HirrCreditReconciliationFindingEntity.builder()
                                .findingReference("HCF-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                                .runId(run.getId())
                                .runReference(run.getRunReference())
                                .discrepancyKey(discKey)
                                .category(CreditReconciliationCategory.REWARD_AND_LEDGER)
                                .discrepancyType(ledgerTxs.isEmpty() ? "REWARD_LEDGER_RECORD_MISSING" : "REWARD_LEDGER_QUANTITY_MISMATCH")
                                .severity("HIGH")
                                .accountPositionId(award.getAccountPositionId())
                                .companyId(award.getCompanyId())
                                .ownerUserId(award.getReferrerUserId())
                                .operationReference(award.getCreditAwardReference())
                                .expectedCredits(expectedQuantity)
                                .actualCredits(ledgerAwardQuantity)
                                .creditDiscrepancyDelta(delta)
                                .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                                .description(String.format("Credit Award Record #%s expected quantity (%s HC) does not match committed ledger transaction awards (%s HC).", award.getCreditAwardReference(), expectedQuantity, ledgerAwardQuantity))
                                .evidenceSummary(String.format("AwardId: %d, AwardRef: %s, Expected: %s, LedgerSum: %s", award.getId(), award.getCreditAwardReference(), expectedQuantity, ledgerAwardQuantity))
                                .build());
                    }
                }
            }
        }

        // 3. Campaign Budget-to-Allocation Verification
        if ("ALL".equals(scope) || "BUDGET_ALLOCATION".equals(scope)) {
            List<CampaignReferralBudgetEntity> budgets;
            if (filterCompanyId != null) {
                budgets = campaignReferralBudgetRepository.findByCompanyId(filterCompanyId);
            } else {
                budgets = campaignReferralBudgetRepository.findAll();
            }

            for (CampaignReferralBudgetEntity budget : budgets) {
                BigDecimal allocated = defaultZero(budget.getAllocatedBudget());
                BigDecimal reserved = defaultZero(budget.getReservedAmount());
                BigDecimal consumed = defaultZero(budget.getConsumedAmount());
                BigDecimal available = defaultZero(budget.getAvailableBudget());

                BigDecimal expectedAvailable = allocated.subtract(reserved).subtract(consumed).setScale(2, RoundingMode.HALF_UP);

                if (available.compareTo(expectedAvailable) != 0) {
                    BigDecimal delta = available.subtract(expectedAvailable).setScale(2, RoundingMode.HALF_UP);
                    String discKey = "BUDGET_ALLOCATION:" + run.getId() + ":" + budget.getId();

                    findingsToSave.add(HirrCreditReconciliationFindingEntity.builder()
                            .findingReference("HCF-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                            .runId(run.getId())
                            .runReference(run.getRunReference())
                            .discrepancyKey(discKey)
                            .category(CreditReconciliationCategory.BUDGET_AND_ALLOCATION)
                            .discrepancyType("CAMPAIGN_BUDGET_INVARIANT_VIOLATION")
                            .severity("MEDIUM")
                            .companyId(budget.getCompanyId())
                            .businessResourceType("CAMPAIGN_BUDGET")
                            .businessResourceId(budget.getId())
                            .expectedCredits(expectedAvailable)
                            .actualCredits(available)
                            .creditDiscrepancyDelta(delta)
                            .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                            .description(String.format("Campaign Budget #%s invariant broken: allocated (%s) != reserved (%s) + consumed (%s) + available (%s). Expected available: %s HC.",
                                    budget.getBudgetCode(), allocated, reserved, consumed, available, expectedAvailable))
                            .evidenceSummary(String.format("BudgetId: %d, Code: %s, Allocated: %s, Reserved: %s, Consumed: %s, Available: %s, Expected: %s",
                                    budget.getId(), budget.getBudgetCode(), allocated, reserved, consumed, available, expectedAvailable))
                            .build());
                }
            }
        }

        if (!findingsToSave.isEmpty()) {
            reconciliationFindingRepository.saveAll(findingsToSave);
        }

        run.setCompletedAt(LocalDateTime.now());
        run.setWalletsScanned(walletsScanned);
        run.setInconsistenciesDetected(findingsToSave.size());
        run.setRunStatus(findingsToSave.isEmpty() ? "COMPLETED" : "COMPLETED_WITH_DISCREPANCIES");
        run = reconciliationRunRepository.save(run);

        String compName = null;
        if (run.getCompanyId() != null) {
            compName = companyRepository.findById(run.getCompanyId()).map(Company::getName).orElse(null);
        }

        return FinancialReconciliationRunDto.builder()
                .id(run.getId())
                .runReference(run.getRunReference())
                .triggerMode(run.getTriggerMode())
                .scopeType(run.getScopeType())
                .companyId(run.getCompanyId())
                .companyName(compName)
                .walletsScanned(run.getWalletsScanned())
                .inconsistenciesDetected(run.getInconsistenciesDetected())
                .executionStatus(run.getRunStatus())
                .initiatedByUserId(run.getInitiatedByUserId())
                .startedAt(run.getStartedAt())
                .completedAt(run.getCompletedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FinancialDrilldownTransactionDto> getTransactionDrilldown(
            Long companyId,
            Long accountPositionId,
            HirrCreditTransactionType transactionType,
            Pageable pageable
    ) {
        Page<HirrCreditLedgerTransactionEntity> txPage;
        if (companyId != null) {
            txPage = ledgerTransactionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId, pageable);
        } else if (accountPositionId != null) {
            txPage = ledgerTransactionRepository.findByAccountPositionIdOrderByCreatedAtDesc(accountPositionId, pageable);
        } else if (transactionType != null) {
            txPage = ledgerTransactionRepository.findByTransactionTypeOrderByCreatedAtDesc(transactionType, pageable);
        } else {
            txPage = ledgerTransactionRepository.findAllByOrderByCreatedAtDesc(pageable);
        }

        Map<Long, String> companyNames = new HashMap<>();

        List<FinancialDrilldownTransactionDto> dtoList = txPage.getContent().stream().map(t -> {
            String compName = null;
            if (t.getCompanyId() != null) {
                compName = companyNames.computeIfAbsent(t.getCompanyId(), id ->
                        companyRepository.findById(id).map(Company::getName).orElse("Tenant #" + id));
            }

            return FinancialDrilldownTransactionDto.builder()
                    .transactionId(t.getId())
                    .transactionReference(t.getTransactionReference())
                    .accountPositionId(t.getAccountPositionId())
                    .companyId(t.getCompanyId())
                    .companyName(compName)
                    .transactionType(t.getTransactionType() != null ? t.getTransactionType().name() : null)
                    .quantity(defaultZero(t.getCreditQuantity()))
                    .signedCreditDelta(defaultZero(t.getSignedCreditDelta()))
                    .creditAwardReference(t.getCreditAwardReference())
                    .status("COMMITTED")
                    .description(t.getTransactionType() != null ? t.getTransactionType().name() : "LEDGER_ENTRY")
                    .createdAt(t.getCreatedAt())
                    .build();
        }).collect(Collectors.toList());

        return new PageImpl<>(dtoList, pageable, txPage.getTotalElements());
    }

    private TenantCreditSummaryDto buildTenantSummary(Company company, LocalDateTime from, LocalDateTime to) {
        Long compId = company.getId();

        BigDecimal issuedInPeriod = defaultZero(ledgerTransactionRepository.sumQuantityByCompanyIdAndTransactionTypeAndCreatedAtBetween(compId, HirrCreditTransactionType.REFERRAL_CREDIT_AWARD, from, to));
        BigDecimal consumedInPeriod = defaultZero(ledgerTransactionRepository.sumQuantityByCompanyIdAndTransactionTypeAndCreatedAtBetween(compId, HirrCreditTransactionType.CREDIT_CONSUMPTION, from, to));
        BigDecimal expiredInPeriod = defaultZero(ledgerTransactionRepository.sumQuantityByCompanyIdAndTransactionTypeAndCreatedAtBetween(compId, HirrCreditTransactionType.CREDIT_EXPIRATION, from, to));
        BigDecimal reversedInPeriod = defaultZero(ledgerTransactionRepository.sumQuantityByCompanyIdAndTransactionTypeAndCreatedAtBetween(compId, HirrCreditTransactionType.REWARD_REVERSAL, from, to));

        BigDecimal availableBalance = defaultZero(accountPositionRepository.sumAvailableCreditsByCompanyId(compId));
        BigDecimal reservedBalance = defaultZero(accountPositionRepository.sumReservedCreditsByCompanyId(compId));
        BigDecimal pendingObligations = defaultZero(accountPositionRepository.sumPendingCreditsByCompanyId(compId));

        BigDecimal allocatedBudget = defaultZero(campaignReferralBudgetRepository.sumAllocatedBudgetByCompanyId(compId));
        BigDecimal remainingBudget = defaultZero(campaignReferralBudgetRepository.sumAvailableBudgetByCompanyId(compId));

        BigDecimal monetaryFundedBalance = BigDecimal.ZERO;
        String monetaryCurrency = "USD";
        List<CompanyReferralFundingAccountEntity> fundingAccounts = fundingAccountRepository.findByCompanyId(compId);
        if (!fundingAccounts.isEmpty()) {
            CompanyReferralFundingAccountEntity primaryAccount = fundingAccounts.get(0);
            monetaryFundedBalance = defaultZero(primaryAccount.getAvailableBalance());
            monetaryCurrency = primaryAccount.getCurrency() != null ? primaryAccount.getCurrency() : "USD";
        }

        int unresolvedExceptions = (int) reconciliationFindingRepository.countByCompanyIdAndResolutionStatus(compId, CreditReconciliationFindingStatus.OPEN);
        String reconStatus = unresolvedExceptions == 0 ? "RECONCILED" : "DISCREPANCY_FLAGGED";

        return TenantCreditSummaryDto.builder()
                .companyId(compId)
                .companyName(company.getName() != null ? company.getName() : "Tenant #" + compId)
                .periodCreditsIssued(issuedInPeriod)
                .periodCreditsConsumed(consumedInPeriod)
                .currentAvailableBalance(availableBalance)
                .currentReservedBalance(reservedBalance)
                .pendingObligations(pendingObligations)
                .periodCreditsExpired(expiredInPeriod)
                .periodCreditsReversed(reversedInPeriod)
                .campaignAllocatedBudget(allocatedBudget)
                .campaignRemainingBudget(remainingBudget)
                .monetaryFundedBalance(monetaryFundedBalance)
                .monetaryCurrency(monetaryCurrency)
                .reconciliationStatus(reconStatus)
                .unresolvedExceptionCount(unresolvedExceptions)
                .lastReconciledAt(LocalDateTime.now())
                .build();
    }

    private List<MonetaryFundingSummaryDto> getFundingSummariesGrouped() {
        List<Object[]> rawGrouped = fundingAccountRepository.sumFundingBalancesGroupedByCurrency();
        if (rawGrouped == null || rawGrouped.isEmpty()) {
            return List.of(MonetaryFundingSummaryDto.builder()
                    .currency("USD")
                    .totalFundedBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .availableBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .reservedBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .accountsCount(0)
                    .build());
        }

        return rawGrouped.stream().map(row -> MonetaryFundingSummaryDto.builder()
                .currency(row[0] != null ? row[0].toString() : "USD")
                .totalFundedBalance(row[1] != null ? (BigDecimal) row[1] : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .availableBalance(row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .reservedBalance(row[3] != null ? (BigDecimal) row[3] : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .accountsCount(row[4] != null ? ((Number) row[4]).intValue() : 0)
                .build()).collect(Collectors.toList());
    }

    private LocalDateTime[] resolveDateRange(String preset, LocalDateTime startDate, LocalDateTime endDate) {
        LocalDateTime now = LocalDateTime.now();
        if (preset != null) {
            return switch (preset.toUpperCase()) {
                case "TODAY" -> new LocalDateTime[]{now.toLocalDate().atStartOfDay(), now};
                case "LAST_7_DAYS" -> new LocalDateTime[]{now.minusDays(7), now};
                case "LAST_30_DAYS" -> new LocalDateTime[]{now.minusDays(30), now};
                case "LAST_90_DAYS" -> new LocalDateTime[]{now.minusDays(90), now};
                case "YEAR_TO_DATE" -> new LocalDateTime[]{LocalDate.of(now.getYear(), 1, 1).atStartOfDay(), now};
                case "ALL_TIME" -> new LocalDateTime[]{LocalDateTime.of(2000, 1, 1, 0, 0), now};
                default -> new LocalDateTime[]{now.minusDays(30), now};
            };
        }

        LocalDateTime from = startDate != null ? startDate : now.minusDays(30);
        LocalDateTime to = endDate != null ? endDate : now;
        return new LocalDateTime[]{from, to};
    }

    private BigDecimal defaultZero(BigDecimal val) {
        return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private Company createStubCompany(Long id) {
        Company c = new Company();
        c.setId(id);
        c.setName("Tenant #" + id);
        return c;
    }
}
