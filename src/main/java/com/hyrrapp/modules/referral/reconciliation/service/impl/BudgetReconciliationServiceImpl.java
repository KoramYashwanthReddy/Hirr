package com.hyrrapp.modules.referral.reconciliation.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.entity.*;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import com.hyrrapp.modules.referral.budget.repository.*;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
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
import com.hyrrapp.modules.referral.reconciliation.entity.ReferralDiscrepancyAuditLogEntity;
import com.hyrrapp.modules.referral.reconciliation.enums.*;
import com.hyrrapp.modules.referral.reconciliation.repository.ReferralBudgetDiscrepancyRepository;
import com.hyrrapp.modules.referral.reconciliation.repository.ReferralBudgetReconciliationRunRepository;
import com.hyrrapp.modules.referral.reconciliation.repository.ReferralDiscrepancyAuditLogRepository;
import com.hyrrapp.modules.referral.reconciliation.service.BudgetReconciliationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetReconciliationServiceImpl implements BudgetReconciliationService {

    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ReferralBudgetReconciliationRunRepository runRepository;
    private final ReferralBudgetDiscrepancyRepository discrepancyRepository;
    private final ReferralDiscrepancyAuditLogRepository discrepancyAuditLogRepository;

    private final CompanyReferralFundingAccountRepository fundingAccountRepository;
    private final CompanyReferralFundingTransactionRepository fundingTransactionRepository;

    private final CampaignReferralBudgetRepository budgetRepository;
    private final CampaignBudgetAllocationRepository allocationRepository;
    private final CampaignBountyReservationRepository reservationRepository;
    private final ReferralBudgetConsumptionRecordRepository consumptionRecordRepository;
    private final ReferralFinancialLimitRepository financialLimitRepository;
    private final RewardDistributionRecordRepository distributionRecordRepository;

    private final CurrencyPrecisionService currencyPrecisionService;
    private final DomainEventPublisher eventPublisher;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReconciliationRunDto initiateReconciliation(Long companyId, InitiateReconciliationRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        ReconciliationScope scope = request.getScope() != null ? request.getScope() :
                (request.getCampaignId() != null ? ReconciliationScope.CAMPAIGN_SPECIFIC : ReconciliationScope.COMPANY_WIDE);

        // Check for concurrent active runs
        boolean inProgress = (request.getCampaignId() != null)
                ? runRepository.existsByCompanyIdAndCampaignIdAndStatusIn(companyId, request.getCampaignId(), List.of(ReconciliationRunStatus.PENDING, ReconciliationRunStatus.RUNNING))
                : runRepository.existsByCompanyIdAndStatusIn(companyId, List.of(ReconciliationRunStatus.PENDING, ReconciliationRunStatus.RUNNING));

        if (inProgress) {
            throw new IllegalStateException("A referral budget reconciliation run is already in progress for this company/scope");
        }

        String runRef = "RECON-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDateTime cutoff = LocalDateTime.now();

        ReferralBudgetReconciliationRunEntity runEntity = ReferralBudgetReconciliationRunEntity.builder()
                .reconciliationReference(runRef)
                .companyId(companyId)
                .campaignId(request.getCampaignId())
                .reconciliationScope(scope)
                .status(ReconciliationRunStatus.RUNNING)
                .startedAt(cutoff)
                .snapshotCutoff(cutoff)
                .initiatedByUserId(actorId)
                .executionTrigger(ExecutionTrigger.MANUAL)
                .summaryNotes(request.getNotes() != null ? request.getNotes() : "Manual reconciliation initiated")
                .recordsExamined(0)
                .discrepanciesDetected(0)
                .discrepanciesResolved(0)
                .build();

        if (!Boolean.TRUE.equals(request.getDryRun())) {
            runEntity = runRepository.save(runEntity);
        }

        publishDomainEvent(EventType.BUDGET_RECONCILIATION_STARTED, runEntity.getId() != null ? runEntity.getId() : 0L, companyId, actorId, Map.of(
                "reconciliationReference", runRef,
                "scope", scope.name(),
                "campaignId", request.getCampaignId() != null ? request.getCampaignId() : "ALL",
                "dryRun", Boolean.TRUE.equals(request.getDryRun())
        ));

        int examinedCount = 0;
        List<ReferralBudgetDiscrepancyEntity> discrepancies = new ArrayList<>();

        // 1. Company Funding Account Reconciliation
        if (scope == ReconciliationScope.COMPANY_WIDE || scope == ReconciliationScope.FUNDING_ONLY) {
            List<CompanyReferralFundingAccountEntity> accounts = fundingAccountRepository.findByCompanyId(companyId);
            examinedCount += accounts.size();

            for (CompanyReferralFundingAccountEntity account : accounts) {
                // Check 1.1: Authoritative transaction history vs stored totalFundedBalance
                List<CompanyReferralFundingTransactionEntity> txs = fundingTransactionRepository.findByFundingAccountId(account.getId());
                examinedCount += txs.size();

                BigDecimal expectedFunded = BigDecimal.ZERO;
                for (CompanyReferralFundingTransactionEntity tx : txs) {
                    if (tx.getStatus() == FundingTransactionStatus.SUCCEEDED) {
                        if (tx.getTransactionType() == FundingTransactionType.DEPOSIT || tx.getTransactionType() == FundingTransactionType.ADJUSTMENT) {
                            expectedFunded = expectedFunded.add(tx.getAmount());
                        } else if (tx.getTransactionType() == FundingTransactionType.REVERSAL || tx.getTransactionType() == FundingTransactionType.REFUND) {
                            expectedFunded = expectedFunded.subtract(tx.getAmount());
                        }
                    }
                }

                if (expectedFunded.compareTo(account.getTotalFundedBalance()) != 0) {
                    discrepancies.add(buildDiscrepancy(
                            runEntity, companyId, null,
                            DiscrepancyCategory.COMPANY_FUNDING_BALANCE_MISMATCH,
                            DiscrepancySeverity.HIGH,
                            "COMPANY_FUNDING_ACCOUNT",
                            account.getAccountNumber(),
                            expectedFunded,
                            account.getTotalFundedBalance(),
                            account.getCurrency(),
                            String.format("Calculated funded balance from transaction history (%s %s) does not match persisted totalFundedBalance (%s %s)",
                                    expectedFunded, account.getCurrency(), account.getTotalFundedBalance(), account.getCurrency())
                    ));
                }

                // Check 1.2: Invariant: availableBalance == totalFundedBalance - reservedBalance - restrictedBalance
                BigDecimal expectedAvailable = account.getTotalFundedBalance()
                        .subtract(account.getReservedBalance())
                        .subtract(account.getRestrictedBalance());

                if (expectedAvailable.compareTo(account.getAvailableBalance()) != 0) {
                    DiscrepancySeverity severity = expectedAvailable.compareTo(BigDecimal.ZERO) < 0 ? DiscrepancySeverity.CRITICAL : DiscrepancySeverity.HIGH;
                    discrepancies.add(buildDiscrepancy(
                            runEntity, companyId, null,
                            DiscrepancyCategory.COMPANY_FUNDING_BALANCE_MISMATCH,
                            severity,
                            "COMPANY_FUNDING_ACCOUNT",
                            account.getAccountNumber(),
                            expectedAvailable,
                            account.getAvailableBalance(),
                            account.getCurrency(),
                            String.format("Funding available balance invariant violated: expected (%s - %s - %s) = %s, but observed %s %s",
                                    account.getTotalFundedBalance(), account.getReservedBalance(), account.getRestrictedBalance(),
                                    expectedAvailable, account.getAvailableBalance(), account.getCurrency())
                    ));
                }

                // Check 1.3: Company reservedBalance vs sum of campaign allocated budgets for this currency
                List<CampaignReferralBudgetEntity> allBudgets = budgetRepository.findByCompanyId(companyId);
                BigDecimal sumCampaignAllocated = allBudgets.stream()
                        .filter(b -> b.getCurrency().equalsIgnoreCase(account.getCurrency()))
                        .map(CampaignReferralBudgetEntity::getAllocatedBudget)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                if (sumCampaignAllocated.compareTo(account.getReservedBalance()) != 0) {
                    discrepancies.add(buildDiscrepancy(
                            runEntity, companyId, null,
                            DiscrepancyCategory.CAMPAIGN_ALLOCATION_MISMATCH,
                            DiscrepancySeverity.MEDIUM,
                            "COMPANY_FUNDING_ACCOUNT",
                            account.getAccountNumber(),
                            sumCampaignAllocated,
                            account.getReservedBalance(),
                            account.getCurrency(),
                            String.format("Total allocated across campaign budgets (%s %s) does not match company funding reserved balance (%s %s)",
                                    sumCampaignAllocated, account.getCurrency(), account.getReservedBalance(), account.getCurrency())
                    ));
                }
            }
        }

        // 2. Campaign Budget Reconciliation
        if (scope == ReconciliationScope.COMPANY_WIDE || scope == ReconciliationScope.CAMPAIGN_SPECIFIC) {
            List<CampaignReferralBudgetEntity> budgets = budgetRepository.findByCompanyId(companyId);
            if (request.getCampaignId() != null) {
                budgets = budgets.stream().filter(b -> b.getCampaignId().equals(request.getCampaignId())).toList();
            }
            examinedCount += budgets.size();

            for (CampaignReferralBudgetEntity budget : budgets) {
                Long campId = budget.getCampaignId();

                // Check 2.1: Available budget formula invariant: available = allocated - reserved - consumed
                BigDecimal expectedAvail = budget.getAllocatedBudget()
                        .subtract(budget.getReservedAmount())
                        .subtract(budget.getConsumedAmount());

                if (expectedAvail.compareTo(budget.getAvailableBudget()) != 0) {
                    DiscrepancySeverity severity = expectedAvail.compareTo(BigDecimal.ZERO) < 0 ? DiscrepancySeverity.CRITICAL : DiscrepancySeverity.HIGH;
                    discrepancies.add(buildDiscrepancy(
                            runEntity, companyId, campId,
                            DiscrepancyCategory.CAMPAIGN_AVAILABLE_BUDGET_MISMATCH,
                            severity,
                            "CAMPAIGN_BUDGET",
                            budget.getBudgetCode(),
                            expectedAvail,
                            budget.getAvailableBudget(),
                            budget.getCurrency(),
                            String.format("Campaign budget available math mismatch: allocated (%s) - reserved (%s) - consumed (%s) = expected %s, but observed available is %s %s",
                                    budget.getAllocatedBudget(), budget.getReservedAmount(), budget.getConsumedAmount(),
                                    expectedAvail, budget.getAvailableBudget(), budget.getCurrency())
                    ));
                }

                // Check 2.2: Campaign allocated budget vs allocation transaction history
                List<CampaignBudgetAllocationEntity> allocs = allocationRepository.findByCompanyIdAndCampaignId(companyId, campId);
                examinedCount += allocs.size();

                BigDecimal expectedAlloc = BigDecimal.ZERO;
                for (CampaignBudgetAllocationEntity alloc : allocs) {
                    if (alloc.getAllocationType() == BudgetAllocationType.INITIAL_ALLOCATION || alloc.getAllocationType() == BudgetAllocationType.INCREASE) {
                        expectedAlloc = expectedAlloc.add(alloc.getAmount());
                    } else if (alloc.getAllocationType() == BudgetAllocationType.DECREASE || alloc.getAllocationType() == BudgetAllocationType.RETURN_TO_COMPANY) {
                        expectedAlloc = expectedAlloc.subtract(alloc.getAmount());
                    }
                }

                if (expectedAlloc.compareTo(budget.getAllocatedBudget()) != 0) {
                    discrepancies.add(buildDiscrepancy(
                            runEntity, companyId, campId,
                            DiscrepancyCategory.CAMPAIGN_ALLOCATION_MISMATCH,
                            DiscrepancySeverity.HIGH,
                            "CAMPAIGN_BUDGET",
                            budget.getBudgetCode(),
                            expectedAlloc,
                            budget.getAllocatedBudget(),
                            budget.getCurrency(),
                            String.format("Calculated allocation from history (%s %s) does not match persisted campaign allocated budget (%s %s)",
                                    expectedAlloc, budget.getCurrency(), budget.getAllocatedBudget(), budget.getCurrency())
                    ));
                }

                // Check 2.3: Campaign reservedAmount vs active reservations
                List<CampaignBountyReservationEntity> reservations = reservationRepository.findByCompanyIdAndCampaignId(companyId, campId);
                examinedCount += reservations.size();

                BigDecimal activeReservedSum = reservations.stream()
                        .filter(r -> r.getStatus() == BountyReservationStatus.RESERVED || r.getStatus() == BountyReservationStatus.PARTIALLY_CONSUMED)
                        .map(CampaignBountyReservationEntity::getRemainingReservedAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                if (activeReservedSum.compareTo(budget.getReservedAmount()) != 0) {
                    discrepancies.add(buildDiscrepancy(
                            runEntity, companyId, campId,
                            DiscrepancyCategory.RESERVATION_COMMITMENT_MISMATCH,
                            DiscrepancySeverity.HIGH,
                            "CAMPAIGN_BUDGET",
                            budget.getBudgetCode(),
                            activeReservedSum,
                            budget.getReservedAmount(),
                            budget.getCurrency(),
                            String.format("Sum of active unconsumed reservations (%s %s) does not match campaign reservedAmount (%s %s)",
                                    activeReservedSum, budget.getCurrency(), budget.getReservedAmount(), budget.getCurrency())
                    ));
                }

                // Check 2.4: Campaign consumedAmount vs consumption records
                List<ReferralBudgetConsumptionRecordEntity> consumptions = consumptionRecordRepository.findByCompanyIdAndCampaignId(companyId, campId);
                examinedCount += consumptions.size();

                BigDecimal consumptionSum = consumptions.stream()
                        .map(ReferralBudgetConsumptionRecordEntity::getConsumedAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                if (consumptionSum.compareTo(budget.getConsumedAmount()) != 0) {
                    discrepancies.add(buildDiscrepancy(
                            runEntity, companyId, campId,
                            DiscrepancyCategory.CONSUMED_BUDGET_MISMATCH,
                            DiscrepancySeverity.HIGH,
                            "CAMPAIGN_BUDGET",
                            budget.getBudgetCode(),
                            consumptionSum,
                            budget.getConsumedAmount(),
                            budget.getCurrency(),
                            String.format("Sum of budget consumption records (%s %s) does not match campaign consumedAmount (%s %s)",
                                    consumptionSum, budget.getCurrency(), budget.getConsumedAmount(), budget.getCurrency())
                    ));
                }

                // Check 2.5: Duplicate consumption detection across payouts
                Map<String, List<ReferralBudgetConsumptionRecordEntity>> groupedByPayout = consumptions.stream()
                        .filter(c -> c.getPayoutReference() != null && !c.getPayoutReference().isBlank())
                        .collect(Collectors.groupingBy(ReferralBudgetConsumptionRecordEntity::getPayoutReference));

                for (Map.Entry<String, List<ReferralBudgetConsumptionRecordEntity>> entry : groupedByPayout.entrySet()) {
                    if (entry.getValue().size() > 1) {
                        BigDecimal totalDup = entry.getValue().stream().map(ReferralBudgetConsumptionRecordEntity::getConsumedAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
                        discrepancies.add(buildDiscrepancy(
                                runEntity, companyId, campId,
                                DiscrepancyCategory.DUPLICATE_CONSUMPTION,
                                DiscrepancySeverity.CRITICAL,
                                "BUDGET_CONSUMPTION_RECORD",
                                entry.getKey(),
                                entry.getValue().get(0).getConsumedAmount(),
                                totalDup,
                                budget.getCurrency(),
                                String.format("Duplicate consumption records detected sharing payoutReference '%s' across %d records",
                                        entry.getKey(), entry.getValue().size())
                        ));
                    }
                }
            }
        }

        // 3. Reward Distribution Record Math Reconciliation
        List<RewardDistributionRecordEntity> distributions = (request.getCampaignId() != null)
                ? distributionRecordRepository.findByCompanyIdAndCampaignId(companyId, request.getCampaignId())
                : distributionRecordRepository.findByCompanyId(companyId);

        examinedCount += distributions.size();
        for (RewardDistributionRecordEntity dist : distributions) {
            BigDecimal expectedNet = dist.getGrossBountyAmount()
                    .subtract(dist.getPlatformCommissionAmount())
                    .subtract(dist.getServiceFeeAmount());

            if (dist.getNetReferrerRewardAmount().compareTo(expectedNet) != 0) {
                discrepancies.add(buildDiscrepancy(
                        runEntity, companyId, dist.getCampaignId(),
                        DiscrepancyCategory.DISTRIBUTION_MATH_MISMATCH,
                        DiscrepancySeverity.HIGH,
                        "REWARD_DISTRIBUTION",
                        dist.getDistributionReference(),
                        expectedNet,
                        dist.getNetReferrerRewardAmount(),
                        dist.getCurrency(),
                        String.format("Reward distribution net reward mismatch: gross (%s) - commission (%s) - fee (%s) = expected %s, but recorded net is %s %s",
                                dist.getGrossBountyAmount(), dist.getPlatformCommissionAmount(), dist.getServiceFeeAmount(),
                                expectedNet, dist.getNetReferrerRewardAmount(), dist.getCurrency())
                ));
            }
        }

        // 4. Monthly Spend Invariant Check (Module 42)
        Optional<ReferralFinancialLimitEntity> compLimitOpt = financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId);
        if (compLimitOpt.isPresent()) {
            ReferralFinancialLimitEntity limit = compLimitOpt.get();
            examinedCount++;

            List<ReferralBudgetConsumptionRecordEntity> allConsumptions = consumptionRecordRepository.findByCompanyId(companyId);
            LocalDateTime windowStart = limit.getSpendPeriodStart() != null ? limit.getSpendPeriodStart().atStartOfDay() : LocalDateTime.now().minusDays(30);

            BigDecimal expectedPeriodSpend = allConsumptions.stream()
                    .filter(c -> c.getCreatedAt() != null && c.getCreatedAt().isAfter(windowStart))
                    .map(ReferralBudgetConsumptionRecordEntity::getConsumedAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (expectedPeriodSpend.compareTo(limit.getCurrentMonthlySpend()) != 0) {
                discrepancies.add(buildDiscrepancy(
                        runEntity, companyId, null,
                        DiscrepancyCategory.MONTHLY_SPEND_MISMATCH,
                        DiscrepancySeverity.LOW,
                        "FINANCIAL_LIMIT",
                        String.valueOf(limit.getId()),
                        expectedPeriodSpend,
                        limit.getCurrentMonthlySpend(),
                        limit.getCurrency(),
                        String.format("Calculated monthly spend (%s %s) from consumptions since %s differs from tracked limit spend (%s %s)",
                                expectedPeriodSpend, limit.getCurrency(), windowStart, limit.getCurrentMonthlySpend(), limit.getCurrency())
                ));
            }
        }

        // Finalize Run
        runEntity.setRecordsExamined(examinedCount);
        runEntity.setDiscrepanciesDetected(discrepancies.size());
        runEntity.setCompletedAt(LocalDateTime.now());
        runEntity.setStatus(discrepancies.isEmpty() ? ReconciliationRunStatus.COMPLETED : ReconciliationRunStatus.COMPLETED_WITH_DISCREPANCIES);

        if (Boolean.TRUE.equals(request.getDryRun())) {
            log.info("Completed dry-run reconciliation {} for company {}: examined {}, discrepancies {}",
                    runRef, companyId, examinedCount, discrepancies.size());
            ReconciliationRunDto dto = toRunDto(runEntity);
            return dto;
        }

        // Persist discrepancies and initial audit logs
        ReferralBudgetReconciliationRunEntity savedRun = runRepository.save(runEntity);
        for (ReferralBudgetDiscrepancyEntity d : discrepancies) {
            d.setReconciliationRun(savedRun);
            ReferralBudgetDiscrepancyEntity savedDisc = discrepancyRepository.save(d);

            ReferralDiscrepancyAuditLogEntity auditLog = ReferralDiscrepancyAuditLogEntity.builder()
                    .discrepancy(savedDisc)
                    .action("DISCREPANCY_DETECTED")
                    .newStatus(DiscrepancyInvestigationStatus.OPEN)
                    .performedByUserId(actorId)
                    .notes("Detected during reconciliation run " + runRef)
                    .build();
            discrepancyAuditLogRepository.save(auditLog);
        }

        publishDomainEvent(EventType.BUDGET_RECONCILIATION_COMPLETED, savedRun.getId(), companyId, actorId, Map.of(
                "reconciliationReference", runRef,
                "status", savedRun.getStatus().name(),
                "recordsExamined", examinedCount,
                "discrepanciesDetected", discrepancies.size()
        ));

        if (!discrepancies.isEmpty()) {
            boolean hasCritical = discrepancies.stream().anyMatch(d -> d.getSeverity() == DiscrepancySeverity.CRITICAL);
            publishDomainEvent(EventType.FINANCIAL_DISCREPANCY_DETECTED, savedRun.getId(), companyId, actorId, Map.of(
                    "reconciliationReference", runRef,
                    "discrepanciesCount", discrepancies.size(),
                    "hasCritical", hasCritical
            ));
        }

        return toRunDto(savedRun);
    }

    @Override
    @Transactional(readOnly = true)
    public ReconciliationRunDto getReconciliationRun(Long companyId, Long runId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralBudgetReconciliationRunEntity entity = runRepository.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("Reconciliation run not found with ID: " + runId));

        if (!entity.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Reconciliation run does not belong to specified company");
        }
        return toRunDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReconciliationRunDto> getReconciliationRuns(Long companyId, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        return runRepository.findByCompanyId(companyId, pageable).map(this::toRunDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralBudgetDiscrepancyDto> getDiscrepancies(Long companyId, Long runId, DiscrepancyInvestigationStatus status, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Page<ReferralBudgetDiscrepancyEntity> page;
        if (runId != null) {
            page = discrepancyRepository.findByReconciliationRunId(runId, pageable);
        } else if (status != null) {
            page = discrepancyRepository.findByCompanyIdAndInvestigationStatus(companyId, status, pageable);
        } else {
            page = discrepancyRepository.findByCompanyId(companyId, pageable);
        }
        return page.map(this::toDiscrepancyDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralBudgetDiscrepancyDto getDiscrepancy(Long companyId, Long discrepancyId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralBudgetDiscrepancyEntity entity = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found with ID: " + discrepancyId));

        if (!entity.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Discrepancy does not belong to specified company");
        }
        return toDiscrepancyDto(entity);
    }

    @Override
    @Transactional
    public ReferralBudgetDiscrepancyDto updateDiscrepancyStatus(Long companyId, Long discrepancyId, DiscrepancyInvestigationRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        ReferralBudgetDiscrepancyEntity discrepancy = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found with ID: " + discrepancyId));

        if (!discrepancy.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Discrepancy does not belong to specified company");
        }

        DiscrepancyInvestigationStatus prevStatus = discrepancy.getInvestigationStatus();
        DiscrepancyInvestigationStatus newStatus = request.getStatus();

        if (newStatus == DiscrepancyInvestigationStatus.RESOLVED || newStatus == DiscrepancyInvestigationStatus.DISMISSED) {
            if (request.getResolutionReason() == null || request.getResolutionReason().isBlank()) {
                throw new BadRequestException("A detailed resolution reason is mandatory when resolving or dismissing a financial discrepancy");
            }
            discrepancy.setResolutionReason(request.getResolutionReason().trim());
            discrepancy.setResolvedByUserId(actorId);
            discrepancy.setResolvedAt(LocalDateTime.now());
        }

        if (request.getAssignedToUserId() != null) {
            discrepancy.setAssignedToUserId(request.getAssignedToUserId());
        }

        discrepancy.setInvestigationStatus(newStatus);
        ReferralBudgetDiscrepancyEntity saved = discrepancyRepository.save(discrepancy);

        // Update run discrepanciesResolved count if resolving
        if (newStatus == DiscrepancyInvestigationStatus.RESOLVED && prevStatus != DiscrepancyInvestigationStatus.RESOLVED) {
            ReferralBudgetReconciliationRunEntity run = discrepancy.getReconciliationRun();
            if (run != null) {
                run.setDiscrepanciesResolved(run.getDiscrepanciesResolved() + 1);
                runRepository.save(run);
            }
        }

        // Record audit log
        ReferralDiscrepancyAuditLogEntity audit = ReferralDiscrepancyAuditLogEntity.builder()
                .discrepancy(saved)
                .action("STATUS_TRANSITION")
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .performedByUserId(actorId)
                .notes(request.getNotes() != null ? request.getNotes() : "Investigation status changed to " + newStatus)
                .build();
        discrepancyAuditLogRepository.save(audit);

        EventType eventType = (newStatus == DiscrepancyInvestigationStatus.RESOLVED)
                ? EventType.FINANCIAL_DISCREPANCY_RESOLVED
                : EventType.FINANCIAL_DISCREPANCY_STATUS_UPDATED;

        publishDomainEvent(eventType, saved.getId(), companyId, actorId, Map.of(
                "discrepancyReference", saved.getDiscrepancyReference(),
                "previousStatus", prevStatus.name(),
                "newStatus", newStatus.name(),
                "category", saved.getCategory().name()
        ));

        return toDiscrepancyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ReconciliationSummaryDto getReconciliationSummary(Long companyId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);

        Page<ReferralBudgetReconciliationRunEntity> runsPage = runRepository.findByCompanyId(companyId, Pageable.ofSize(1));
        LocalDateTime latestRunAt = null;
        ReconciliationRunStatus latestStatus = null;

        if (!runsPage.isEmpty()) {
            ReferralBudgetReconciliationRunEntity latest = runsPage.getContent().get(0);
            latestRunAt = latest.getStartedAt();
            latestStatus = latest.getStatus();
        }

        long openCount = discrepancyRepository.countByCompanyIdAndInvestigationStatus(companyId, DiscrepancyInvestigationStatus.OPEN);
        long underInvestCount = discrepancyRepository.countByCompanyIdAndInvestigationStatus(companyId, DiscrepancyInvestigationStatus.UNDER_INVESTIGATION);

        return ReconciliationSummaryDto.builder()
                .companyId(companyId)
                .latestRunAt(latestRunAt)
                .latestRunStatus(latestStatus)
                .totalRuns(runsPage.getTotalElements())
                .openDiscrepanciesCount(openCount + underInvestCount)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DiscrepancyAuditLogDto> getDiscrepancyAuditLogs(Long companyId, Long discrepancyId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        return discrepancyAuditLogRepository.findByDiscrepancyIdOrderByCreatedAtDesc(discrepancyId).stream()
                .map(this::toAuditLogDto)
                .toList();
    }

    private ReferralBudgetDiscrepancyEntity buildDiscrepancy(
            ReferralBudgetReconciliationRunEntity run,
            Long companyId,
            Long campaignId,
            DiscrepancyCategory category,
            DiscrepancySeverity severity,
            String recordType,
            String recordId,
            BigDecimal expected,
            BigDecimal observed,
            String currency,
            String evidence) {

        BigDecimal diff = (observed != null && expected != null)
                ? observed.subtract(expected).abs()
                : BigDecimal.ZERO;

        String ref = "DISC-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        return ReferralBudgetDiscrepancyEntity.builder()
                .discrepancyReference(ref)
                .reconciliationRun(run)
                .companyId(companyId)
                .campaignId(campaignId)
                .category(category)
                .severity(severity)
                .financialRecordType(recordType)
                .financialRecordId(recordId)
                .expectedAmount(expected)
                .observedAmount(observed)
                .differenceAmount(diff)
                .currency(currency != null ? currency : "USD")
                .investigationStatus(DiscrepancyInvestigationStatus.OPEN)
                .detectionEvidence(evidence)
                .build();
    }

    private void validateCompanyAccess(Long companyId, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Authentication required");
        }
        boolean isSuperAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("SUPER_ADMIN"));
        if (isSuperAdmin) {
            return;
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new UnauthorizedException("User not found: " + authentication.getName()));

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("User is not an active member of company " + companyId);
        }

        CompanyRole role = memberOpt.get().getRole();
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("User must have COMPANY_OWNER or COMPANY_ADMIN role within the company to perform reconciliation");
        }
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null) return null;
        return userRepository.findByEmail(authentication.getName())
                .map(User::getId)
                .orElse(null);
    }

    private void publishDomainEvent(EventType eventType, Long aggregateId, Long companyId, Long actorId, Map<String, Object> payload) {
        try {
            DomainEvent event = DomainEvent.builder()
                    .eventType(eventType)
                    .aggregateType("BudgetReconciliation")
                    .aggregateId(aggregateId)
                    .userId(actorId)
                    .tenantId(String.valueOf(companyId))
                    .correlationId(UUID.randomUUID().toString())
                    .payload(payload)
                    .occurredAt(LocalDateTime.now())
                    .build();
            eventPublisher.publish(event);
        } catch (Exception ex) {
            log.warn("Failed to publish domain event {}: {}", eventType, ex.getMessage());
        }
    }

    private ReconciliationRunDto toRunDto(ReferralBudgetReconciliationRunEntity entity) {
        return ReconciliationRunDto.builder()
                .id(entity.getId())
                .reconciliationReference(entity.getReconciliationReference())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .reconciliationScope(entity.getReconciliationScope())
                .status(entity.getStatus())
                .recordsExamined(entity.getRecordsExamined())
                .discrepanciesDetected(entity.getDiscrepanciesDetected())
                .discrepanciesResolved(entity.getDiscrepanciesResolved())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .initiatedByUserId(entity.getInitiatedByUserId())
                .executionTrigger(entity.getExecutionTrigger())
                .snapshotCutoff(entity.getSnapshotCutoff())
                .summaryNotes(entity.getSummaryNotes())
                .failureReason(entity.getFailureReason())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ReferralBudgetDiscrepancyDto toDiscrepancyDto(ReferralBudgetDiscrepancyEntity entity) {
        return ReferralBudgetDiscrepancyDto.builder()
                .id(entity.getId())
                .discrepancyReference(entity.getDiscrepancyReference())
                .reconciliationRunId(entity.getReconciliationRun() != null ? entity.getReconciliationRun().getId() : null)
                .reconciliationReference(entity.getReconciliationRun() != null ? entity.getReconciliationRun().getReconciliationReference() : null)
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .category(entity.getCategory())
                .severity(entity.getSeverity())
                .financialRecordType(entity.getFinancialRecordType())
                .financialRecordId(entity.getFinancialRecordId())
                .expectedAmount(entity.getExpectedAmount())
                .observedAmount(entity.getObservedAmount())
                .differenceAmount(entity.getDifferenceAmount())
                .currency(entity.getCurrency())
                .investigationStatus(entity.getInvestigationStatus())
                .assignedToUserId(entity.getAssignedToUserId())
                .resolutionReason(entity.getResolutionReason())
                .resolvedByUserId(entity.getResolvedByUserId())
                .resolvedAt(entity.getResolvedAt())
                .detectionEvidence(entity.getDetectionEvidence())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private DiscrepancyAuditLogDto toAuditLogDto(ReferralDiscrepancyAuditLogEntity entity) {
        return DiscrepancyAuditLogDto.builder()
                .id(entity.getId())
                .discrepancyId(entity.getDiscrepancy() != null ? entity.getDiscrepancy().getId() : null)
                .action(entity.getAction())
                .previousStatus(entity.getPreviousStatus())
                .newStatus(entity.getNewStatus())
                .performedByUserId(entity.getPerformedByUserId())
                .notes(entity.getNotes())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

