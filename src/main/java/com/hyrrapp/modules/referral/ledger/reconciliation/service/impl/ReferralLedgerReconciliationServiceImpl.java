package com.hyrrapp.modules.referral.ledger.reconciliation.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.budget.repository.CampaignReferralBudgetRepository;
import com.hyrrapp.modules.referral.compensation.entity.ReferralRewardCompensationRecordEntity;
import com.hyrrapp.modules.referral.compensation.enums.CompensationImpactDecisionOutcome;
import com.hyrrapp.modules.referral.compensation.repository.ReferralRewardCompensationRecordRepository;
import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.repository.ReferralPendingPayableRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralRewardEscrowAllocationRepository;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerAccountEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerEntryEntity;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerJournalEntity;
import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import com.hyrrapp.modules.referral.ledger.enums.EntryDirection;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.*;
import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerDiscrepancyAuditLogEntity;
import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerDiscrepancyEntity;
import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerReconciliationRunEntity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.*;
import com.hyrrapp.modules.referral.ledger.reconciliation.repository.ReferralLedgerDiscrepancyAuditLogRepository;
import com.hyrrapp.modules.referral.ledger.reconciliation.repository.ReferralLedgerDiscrepancyRepository;
import com.hyrrapp.modules.referral.ledger.reconciliation.repository.ReferralLedgerReconciliationRunRepository;
import com.hyrrapp.modules.referral.ledger.reconciliation.service.ReferralLedgerReconciliationService;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerAccountRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerEntryRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerJournalRepository;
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

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralLedgerReconciliationServiceImpl implements ReferralLedgerReconciliationService {

    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ReferralLedgerJournalRepository journalRepository;
    private final ReferralLedgerEntryRepository entryRepository;
    private final ReferralLedgerAccountRepository accountRepository;
    private final ReferralRewardEscrowAllocationRepository escrowAllocationRepository;
    private final ReferralPendingPayableRepository pendingPayableRepository;
    private final ReferralRewardCompensationRecordRepository compensationRecordRepository;
    private final CampaignReferralBudgetRepository budgetRepository;
    private final ReferralLedgerReconciliationRunRepository runRepository;
    private final ReferralLedgerDiscrepancyRepository discrepancyRepository;
    private final ReferralLedgerDiscrepancyAuditLogRepository discrepancyAuditLogRepository;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LedgerReconciliationRunDto initiateReconciliation(InitiateLedgerReconciliationRequest request, Authentication authentication) {
        validateAccess(request.getCompanyId(), request.getScope(), authentication);
        Long actorId = resolveUserId(authentication);

        String idempotencyKey = request.getIdempotencyKey();
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<ReferralLedgerReconciliationRunEntity> existing = runRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Reconciliation run with idempotency key {} already exists. Returning existing run.", idempotencyKey);
                return mapToRunDto(existing.get());
            }
        } else {
            idempotencyKey = "LREC-IDEM-" + UUID.randomUUID();
        }

        // Prevent concurrent running reconciliations
        boolean inProgress = (request.getScope() == LedgerReconciliationScope.GLOBAL)
                ? runRepository.existsByScopeAndStatusIn(LedgerReconciliationScope.GLOBAL, List.of(LedgerReconciliationRunStatus.PENDING, LedgerReconciliationRunStatus.RUNNING))
                : runRepository.existsByCompanyIdAndStatusIn(request.getCompanyId(), List.of(LedgerReconciliationRunStatus.PENDING, LedgerReconciliationRunStatus.RUNNING));

        if (inProgress) {
            throw new IllegalStateException("A ledger reconciliation run is already in progress for this scope/company");
        }

        String runRef = "LRUN-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ReferralLedgerReconciliationRunEntity runEntity = ReferralLedgerReconciliationRunEntity.builder()
                .runReference(runRef)
                .reconciliationType(request.getReconciliationType())
                .scope(request.getScope())
                .companyId(request.getCompanyId())
                .status(LedgerReconciliationRunStatus.RUNNING)
                .startedAt(LocalDateTime.now())
                .initiatedByUserId(actorId)
                .triggerType(ReconciliationTrigger.MANUAL)
                .periodStart(request.getPeriodStart())
                .periodEnd(request.getPeriodEnd())
                .summaryNotes(request.getSummaryNotes())
                .idempotencyKey(idempotencyKey)
                .build();

        runEntity = runRepository.save(runEntity);

        try {
            executeReconciliationChecks(runEntity);
            runEntity.setStatus(LedgerReconciliationRunStatus.COMPLETED);
            runEntity.setCompletedAt(LocalDateTime.now());
        } catch (Exception ex) {
            log.error("Reconciliation run {} failed: {}", runRef, ex.getMessage(), ex);
            runEntity.setStatus(LedgerReconciliationRunStatus.FAILED);
            runEntity.setFailureReason(ex.getMessage());
            runEntity.setCompletedAt(LocalDateTime.now());
        }

        runEntity = runRepository.save(runEntity);
        return mapToRunDto(runEntity);
    }

    private void executeReconciliationChecks(ReferralLedgerReconciliationRunEntity run) {
        int recordsExamined = 0;
        int checksPassed = 0;
        int checksFailed = 0;
        List<ReferralLedgerDiscrepancyEntity> discoveredDiscrepancies = new ArrayList<>();

        Long companyId = run.getCompanyId();
        LedgerReconciliationType type = run.getReconciliationType();

        // 1. Double-Entry Journal Integrity Checks
        if (type == LedgerReconciliationType.FULL_END_TO_END || type == LedgerReconciliationType.LEDGER_INTEGRITY_ONLY) {
            List<ReferralLedgerJournalEntity> journals = (companyId != null)
                    ? journalRepository.findByCompanyId(companyId)
                    : journalRepository.findAll();

            recordsExamined += journals.size();

            Map<String, List<ReferralLedgerJournalEntity>> sourceEventJournals = new HashMap<>();

            for (ReferralLedgerJournalEntity journal : journals) {
                // Check 1: Journal Balance (Header)
                if (journal.getTotalDebitAmount() == null || journal.getTotalCreditAmount() == null
                        || journal.getTotalDebitAmount().compareTo(journal.getTotalCreditAmount()) != 0) {
                    checksFailed++;
                    discoveredDiscrepancies.add(buildDiscrepancy(
                            run,
                            LedgerDiscrepancyCategory.JOURNAL_IMBALANCE,
                            LedgerDiscrepancySeverity.CRITICAL,
                            FinancialRecordType.JOURNAL,
                            journal.getJournalNumber(),
                            "Total debit must equal total credit",
                            "Debit: " + journal.getTotalDebitAmount() + ", Credit: " + journal.getTotalCreditAmount(),
                            (journal.getTotalDebitAmount() != null && journal.getTotalCreditAmount() != null)
                                    ? journal.getTotalDebitAmount().subtract(journal.getTotalCreditAmount()).abs() : BigDecimal.ZERO,
                            journal.getCurrency(),
                            journal.getCompanyId()
                    ));
                } else {
                    checksPassed++;
                }

                // Check 2: Journal Entries Balance & Immutability Integrity
                List<ReferralLedgerEntryEntity> entries = entryRepository.findByJournalIdOrderByEntrySequenceAsc(journal.getId());
                if (entries == null || entries.size() < 2) {
                    checksFailed++;
                    discoveredDiscrepancies.add(buildDiscrepancy(
                            run,
                            LedgerDiscrepancyCategory.JOURNAL_IMBALANCE,
                            LedgerDiscrepancySeverity.HIGH,
                            FinancialRecordType.JOURNAL,
                            journal.getJournalNumber(),
                            "Posted journal must have at least 2 entries",
                            "Found " + (entries != null ? entries.size() : 0) + " entries",
                            BigDecimal.ZERO,
                            journal.getCurrency(),
                            journal.getCompanyId()
                    ));
                } else {
                    BigDecimal sumDebits = BigDecimal.ZERO;
                    BigDecimal sumCredits = BigDecimal.ZERO;
                    boolean currencyMismatch = false;
                    boolean invalidAccount = false;
                    boolean nonPositiveAmount = false;

                    for (ReferralLedgerEntryEntity entry : entries) {
                        if (entry.getAmount() == null || entry.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                            nonPositiveAmount = true;
                        }

                        if (!entry.getCurrency().equalsIgnoreCase(journal.getCurrency())) {
                            currencyMismatch = true;
                        }

                        if (!accountRepository.existsByAccountCode(entry.getAccountCode())) {
                            invalidAccount = true;
                        }

                        if (entry.getDirection() == EntryDirection.DEBIT) {
                            sumDebits = sumDebits.add(entry.getAmount());
                        } else if (entry.getDirection() == EntryDirection.CREDIT) {
                            sumCredits = sumCredits.add(entry.getAmount());
                        }
                    }

                    if (nonPositiveAmount) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.AMOUNT_MISMATCH,
                                LedgerDiscrepancySeverity.HIGH,
                                FinancialRecordType.JOURNAL,
                                journal.getJournalNumber(),
                                "All entry amounts must be strictly positive",
                                "Found entry with zero or negative amount",
                                BigDecimal.ZERO,
                                journal.getCurrency(),
                                journal.getCompanyId()
                        ));
                    }

                    if (currencyMismatch) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.CURRENCY_MISMATCH,
                                LedgerDiscrepancySeverity.HIGH,
                                FinancialRecordType.JOURNAL,
                                journal.getJournalNumber(),
                                "All entries must have the same currency as journal (" + journal.getCurrency() + ")",
                                "Found entry with mismatched currency",
                                BigDecimal.ZERO,
                                journal.getCurrency(),
                                journal.getCompanyId()
                        ));
                    }

                    if (invalidAccount) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.INVALID_ACCOUNT_ASSOCIATION,
                                LedgerDiscrepancySeverity.HIGH,
                                FinancialRecordType.JOURNAL,
                                journal.getJournalNumber(),
                                "Entries must reference registered accounts",
                                "Found entry referencing unregistered account code",
                                BigDecimal.ZERO,
                                journal.getCurrency(),
                                journal.getCompanyId()
                        ));
                    }

                    if (sumDebits.compareTo(journal.getTotalDebitAmount()) != 0 || sumCredits.compareTo(journal.getTotalCreditAmount()) != 0) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.SUSPECTED_IMMUTABLE_ALTERATION,
                                LedgerDiscrepancySeverity.CRITICAL,
                                FinancialRecordType.JOURNAL,
                                journal.getJournalNumber(),
                                "Sum of entries must equal header totals (Debits: " + journal.getTotalDebitAmount() + ", Credits: " + journal.getTotalCreditAmount() + ")",
                                "Entries sum Debits: " + sumDebits + ", Credits: " + sumCredits,
                                sumDebits.subtract(journal.getTotalDebitAmount()).abs(),
                                journal.getCurrency(),
                                journal.getCompanyId()
                        ));
                    } else {
                        checksPassed++;
                    }
                }

                // Check 3: Compensating Journal Linkage Invariants
                if (journal.getReversalOfJournalId() != null) {
                    Optional<ReferralLedgerJournalEntity> origOpt = journalRepository.findById(journal.getReversalOfJournalId());
                    if (origOpt.isEmpty()) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.INVALID_COMPENSATING_TRANSACTION,
                                LedgerDiscrepancySeverity.HIGH,
                                FinancialRecordType.JOURNAL,
                                journal.getJournalNumber(),
                                "Referenced original journal ID " + journal.getReversalOfJournalId() + " must exist",
                                "Original journal not found",
                                BigDecimal.ZERO,
                                journal.getCurrency(),
                                journal.getCompanyId()
                        ));
                    } else {
                        ReferralLedgerJournalEntity orig = origOpt.get();
                        if (orig.getPostingStatus() != PostingStatus.COMPENSATED || !journal.getId().equals(orig.getReversedByJournalId())) {
                            checksFailed++;
                            discoveredDiscrepancies.add(buildDiscrepancy(
                                    run,
                                    LedgerDiscrepancyCategory.INVALID_COMPENSATING_TRANSACTION,
                                    LedgerDiscrepancySeverity.HIGH,
                                    FinancialRecordType.JOURNAL,
                                    journal.getJournalNumber(),
                                    "Original journal must be COMPENSATED and point to reversal journal ID " + journal.getId(),
                                    "Original status: " + orig.getPostingStatus() + ", reversedBy: " + orig.getReversedByJournalId(),
                                    BigDecimal.ZERO,
                                    journal.getCurrency(),
                                    journal.getCompanyId()
                            ));
                        } else {
                            checksPassed++;
                        }
                    }
                }

                // Track for duplicate postings
                if (journal.getPostingStatus() == PostingStatus.POSTED && journal.getReversalOfJournalId() == null) {
                    String eventKey = journal.getSourceModule() + ":" + journal.getSourceEventReference();
                    sourceEventJournals.computeIfAbsent(eventKey, k -> new ArrayList<>()).add(journal);
                }
            }

            // Check 4: Duplicate Postings
            for (Map.Entry<String, List<ReferralLedgerJournalEntity>> entry : sourceEventJournals.entrySet()) {
                if (entry.getValue().size() > 1) {
                    checksFailed++;
                    discoveredDiscrepancies.add(buildDiscrepancy(
                            run,
                            LedgerDiscrepancyCategory.DUPLICATE_POSTING,
                            LedgerDiscrepancySeverity.HIGH,
                            FinancialRecordType.JOURNAL,
                            entry.getKey(),
                            "Only one primary posted journal permitted for source event " + entry.getKey(),
                            "Found " + entry.getValue().size() + " posted journals: " +
                                    entry.getValue().stream().map(ReferralLedgerJournalEntity::getJournalNumber).toList(),
                            BigDecimal.ZERO,
                            entry.getValue().get(0).getCurrency(),
                            entry.getValue().get(0).getCompanyId()
                    ));
                }
            }
        }

        // 2. Operational-to-Ledger Reconciliation
        if (type == LedgerReconciliationType.FULL_END_TO_END || type == LedgerReconciliationType.OPERATIONAL_RECONCILIATION_ONLY) {
            // Escrow Allocations
            List<ReferralRewardEscrowAllocationEntity> allocations = (companyId != null)
                    ? escrowAllocationRepository.findByCompanyId(companyId)
                    : escrowAllocationRepository.findAll();

            recordsExamined += allocations.size();

            for (ReferralRewardEscrowAllocationEntity alloc : allocations) {
                if (alloc.getLedgerJournalId() == null && alloc.getLedgerJournalNumber() == null) {
                    checksFailed++;
                    discoveredDiscrepancies.add(buildDiscrepancy(
                            run,
                            LedgerDiscrepancyCategory.MISSING_REQUIRED_JOURNAL,
                            LedgerDiscrepancySeverity.HIGH,
                            FinancialRecordType.ESCROW_ALLOCATION,
                            alloc.getAllocationReference(),
                            "Escrow allocation must have an associated ledger journal",
                            "Allocation journal ID and number are both null",
                            alloc.getGrossAmount(),
                            alloc.getCurrency(),
                            alloc.getCompanyId()
                    ));
                } else {
                    Optional<ReferralLedgerJournalEntity> jOpt = alloc.getLedgerJournalId() != null
                            ? journalRepository.findById(alloc.getLedgerJournalId())
                            : journalRepository.findByJournalNumber(alloc.getLedgerJournalNumber());

                    if (jOpt.isEmpty()) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.ORPHANED_JOURNAL_REFERENCE,
                                LedgerDiscrepancySeverity.HIGH,
                                FinancialRecordType.ESCROW_ALLOCATION,
                                alloc.getAllocationReference(),
                                "Referenced journal must exist in the ledger",
                                "Journal ID " + alloc.getLedgerJournalId() + " / Number " + alloc.getLedgerJournalNumber() + " not found",
                                alloc.getGrossAmount(),
                                alloc.getCurrency(),
                                alloc.getCompanyId()
                        ));
                    } else {
                        ReferralLedgerJournalEntity j = jOpt.get();
                        // Amount check
                        if (alloc.getGrossAmount().compareTo(j.getTotalDebitAmount()) != 0) {
                            checksFailed++;
                            discoveredDiscrepancies.add(buildDiscrepancy(
                                    run,
                                    LedgerDiscrepancyCategory.AMOUNT_MISMATCH,
                                    LedgerDiscrepancySeverity.MEDIUM,
                                    FinancialRecordType.ESCROW_ALLOCATION,
                                    alloc.getAllocationReference(),
                                    "Escrow gross amount (" + alloc.getGrossAmount() + ") must match journal total debit (" + j.getTotalDebitAmount() + ")",
                                    "Gross amount: " + alloc.getGrossAmount() + ", Journal debit: " + j.getTotalDebitAmount(),
                                    alloc.getGrossAmount().subtract(j.getTotalDebitAmount()).abs(),
                                    alloc.getCurrency(),
                                    alloc.getCompanyId()
                            ));
                        } else {
                            checksPassed++;
                        }

                        // Currency check
                        if (!alloc.getCurrency().equalsIgnoreCase(j.getCurrency())) {
                            checksFailed++;
                            discoveredDiscrepancies.add(buildDiscrepancy(
                                    run,
                                    LedgerDiscrepancyCategory.CURRENCY_MISMATCH,
                                    LedgerDiscrepancySeverity.MEDIUM,
                                    FinancialRecordType.ESCROW_ALLOCATION,
                                    alloc.getAllocationReference(),
                                    "Escrow currency (" + alloc.getCurrency() + ") must match journal currency (" + j.getCurrency() + ")",
                                    "Escrow: " + alloc.getCurrency() + ", Journal: " + j.getCurrency(),
                                    BigDecimal.ZERO,
                                    alloc.getCurrency(),
                                    alloc.getCompanyId()
                            ));
                        } else {
                            checksPassed++;
                        }

                        // Forfeited status check: If allocation is forfeited, journal should be COMPENSATED
                        if (alloc.getStatus() == EscrowAllocationStatus.FORFEITED && j.getPostingStatus() != PostingStatus.COMPENSATED) {
                            checksFailed++;
                            discoveredDiscrepancies.add(buildDiscrepancy(
                                    run,
                                    LedgerDiscrepancyCategory.ESCROW_PAYABLE_INCONSISTENCY,
                                    LedgerDiscrepancySeverity.HIGH,
                                    FinancialRecordType.ESCROW_ALLOCATION,
                                    alloc.getAllocationReference(),
                                    "Forfeited escrow allocation journal must be COMPENSATED",
                                    "Journal posting status is: " + j.getPostingStatus(),
                                    alloc.getGrossAmount(),
                                    alloc.getCurrency(),
                                    alloc.getCompanyId()
                            ));
                        }
                    }
                }
            }

            // Pending Payables
            List<ReferralPendingPayableEntity> payables = (companyId != null)
                    ? pendingPayableRepository.findByCompanyId(companyId)
                    : pendingPayableRepository.findAll();

            recordsExamined += payables.size();

            for (ReferralPendingPayableEntity payable : payables) {
                Optional<ReferralRewardEscrowAllocationEntity> allocOpt = escrowAllocationRepository.findById(payable.getAllocationId());
                if (allocOpt.isEmpty()) {
                    checksFailed++;
                    discoveredDiscrepancies.add(buildDiscrepancy(
                            run,
                            LedgerDiscrepancyCategory.ORPHANED_JOURNAL_REFERENCE,
                            LedgerDiscrepancySeverity.HIGH,
                            FinancialRecordType.PENDING_PAYABLE,
                            payable.getPayableReference(),
                            "Pending payable must reference an existing escrow allocation (ID " + payable.getAllocationId() + ")",
                            "Escrow allocation not found",
                            payable.getGrossAmount(),
                            payable.getCurrency(),
                            payable.getCompanyId()
                    ));
                } else {
                    ReferralRewardEscrowAllocationEntity alloc = allocOpt.get();
                    if (payable.getGrossAmount().compareTo(alloc.getGrossAmount()) != 0) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.AMOUNT_MISMATCH,
                                LedgerDiscrepancySeverity.MEDIUM,
                                FinancialRecordType.PENDING_PAYABLE,
                                payable.getPayableReference(),
                                "Payable gross amount (" + payable.getGrossAmount() + ") must match allocation gross amount (" + alloc.getGrossAmount() + ")",
                                "Payable gross: " + payable.getGrossAmount() + ", Allocation gross: " + alloc.getGrossAmount(),
                                payable.getGrossAmount().subtract(alloc.getGrossAmount()).abs(),
                                payable.getCurrency(),
                                payable.getCompanyId()
                        ));
                    } else {
                        checksPassed++;
                    }

                    if (payable.getNetPayableAmount().compareTo(alloc.getNetPayableAmount()) != 0) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.AMOUNT_MISMATCH,
                                LedgerDiscrepancySeverity.MEDIUM,
                                FinancialRecordType.PENDING_PAYABLE,
                                payable.getPayableReference(),
                                "Payable net amount (" + payable.getNetPayableAmount() + ") must match allocation net amount (" + alloc.getNetPayableAmount() + ")",
                                "Payable net: " + payable.getNetPayableAmount() + ", Allocation net: " + alloc.getNetPayableAmount(),
                                payable.getNetPayableAmount().subtract(alloc.getNetPayableAmount()).abs(),
                                payable.getCurrency(),
                                payable.getCompanyId()
                        ));
                    }

                    // Status consistency
                    if (payable.getStatus() == PendingPayableStatus.FORFEITED && alloc.getStatus() != EscrowAllocationStatus.FORFEITED) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.ESCROW_PAYABLE_INCONSISTENCY,
                                LedgerDiscrepancySeverity.MEDIUM,
                                FinancialRecordType.PENDING_PAYABLE,
                                payable.getPayableReference(),
                                "Forfeited payable must correspond to a FORFEITED escrow allocation",
                                "Allocation status is: " + alloc.getStatus(),
                                payable.getGrossAmount(),
                                payable.getCurrency(),
                                payable.getCompanyId()
                        ));
                    }
                }
            }

            // Early Termination Compensation Records
            List<ReferralRewardCompensationRecordEntity> compRecords = (companyId != null)
                    ? compensationRecordRepository.findByCompanyId(companyId)
                    : compensationRecordRepository.findAll();

            recordsExamined += compRecords.size();

            for (ReferralRewardCompensationRecordEntity rec : compRecords) {
                if (rec.getDecisionOutcome() == CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED) {
                    if (rec.getCompensatingJournalId() == null || rec.getOriginalJournalId() == null) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.INVALID_COMPENSATING_TRANSACTION,
                                LedgerDiscrepancySeverity.HIGH,
                                FinancialRecordType.COMPENSATION_RECORD,
                                rec.getCompensationReference(),
                                "Compensation record with outcome COMPENSATING_JOURNAL_POSTED must reference original and compensating journals",
                                "Original Journal ID: " + rec.getOriginalJournalId() + ", Compensating Journal ID: " + rec.getCompensatingJournalId(),
                                rec.getGrossAmount(),
                                rec.getCurrency(),
                                rec.getCompanyId()
                        ));
                    } else {
                        Optional<ReferralLedgerJournalEntity> origOpt = journalRepository.findById(rec.getOriginalJournalId());
                        Optional<ReferralLedgerJournalEntity> compOpt = journalRepository.findById(rec.getCompensatingJournalId());

                        if (origOpt.isEmpty() || compOpt.isEmpty()) {
                            checksFailed++;
                            discoveredDiscrepancies.add(buildDiscrepancy(
                                    run,
                                    LedgerDiscrepancyCategory.ORPHANED_JOURNAL_REFERENCE,
                                    LedgerDiscrepancySeverity.HIGH,
                                    FinancialRecordType.COMPENSATION_RECORD,
                                    rec.getCompensationReference(),
                                    "Referenced journals must exist in the ledger",
                                    "Orig present: " + origOpt.isPresent() + ", Comp present: " + compOpt.isPresent(),
                                    rec.getGrossAmount(),
                                    rec.getCurrency(),
                                    rec.getCompanyId()
                            ));
                        } else {
                            ReferralLedgerJournalEntity orig = origOpt.get();
                            ReferralLedgerJournalEntity comp = compOpt.get();

                            if (orig.getPostingStatus() != PostingStatus.COMPENSATED || !orig.getId().equals(comp.getReversalOfJournalId())) {
                                checksFailed++;
                                discoveredDiscrepancies.add(buildDiscrepancy(
                                        run,
                                        LedgerDiscrepancyCategory.INVALID_COMPENSATING_TRANSACTION,
                                        LedgerDiscrepancySeverity.HIGH,
                                        FinancialRecordType.COMPENSATION_RECORD,
                                        rec.getCompensationReference(),
                                        "Compensating journal must reverse original journal and original must be marked COMPENSATED",
                                        "Orig status: " + orig.getPostingStatus() + ", Comp reversalOf: " + comp.getReversalOfJournalId(),
                                        rec.getGrossAmount(),
                                        rec.getCurrency(),
                                        rec.getCompanyId()
                                ));
                            } else {
                                checksPassed++;
                            }
                        }
                    }
                }
            }

            // Campaign Budget Consistency Check
            if (companyId != null) {
                List<CampaignReferralBudgetEntity> budgets = budgetRepository.findByCompanyId(companyId);
                for (CampaignReferralBudgetEntity budget : budgets) {
                    BigDecimal consumed = budget.getConsumedAmount() != null ? budget.getConsumedAmount() : BigDecimal.ZERO;
                    // Sum of gross amount of all active escrow allocations for this campaign
                    BigDecimal activeEscrowTotal = escrowAllocationRepository.findByCompanyId(companyId).stream()
                            .filter(a -> a.getCampaignId() != null && a.getCampaignId().equals(budget.getCampaignId()))
                            .filter(a -> a.getStatus() == EscrowAllocationStatus.ALLOCATED || a.getStatus() == EscrowAllocationStatus.HELD_IN_ESCROW || a.getStatus() == EscrowAllocationStatus.MATURED || a.getStatus() == EscrowAllocationStatus.RELEASED)
                            .map(ReferralRewardEscrowAllocationEntity::getGrossAmount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    if (consumed.compareTo(activeEscrowTotal) != 0) {
                        checksFailed++;
                        discoveredDiscrepancies.add(buildDiscrepancy(
                                run,
                                LedgerDiscrepancyCategory.BUDGET_LEDGER_MISMATCH,
                                LedgerDiscrepancySeverity.MEDIUM,
                                FinancialRecordType.CAMPAIGN_BUDGET,
                                "CAMPAIGN-" + budget.getCampaignId(),
                                "Campaign budget consumed amount (" + consumed + ") must equal active escrow total (" + activeEscrowTotal + ")",
                                "Budget consumed: " + consumed + ", Active escrow total: " + activeEscrowTotal,
                                consumed.subtract(activeEscrowTotal).abs(),
                                budget.getCurrency(),
                                budget.getCompanyId()
                        ));
                    } else {
                        checksPassed++;
                    }
                }
            }
        }

        // 3. Trial Balance Verification
        if (type == LedgerReconciliationType.FULL_END_TO_END || type == LedgerReconciliationType.TRIAL_BALANCE_ONLY) {
            List<ReferralLedgerEntryRepository.AccountBalanceProjection> balances = (companyId != null)
                    ? entryRepository.calculatePostedBalancesByCompany(companyId)
                    : entryRepository.calculatePostedBalancesAll();

            Map<String, BigDecimal> debitsByCurrency = new HashMap<>();
            Map<String, BigDecimal> creditsByCurrency = new HashMap<>();

            for (ReferralLedgerEntryRepository.AccountBalanceProjection bal : balances) {
                String curr = bal.getCurrency() != null ? bal.getCurrency() : "USD";
                debitsByCurrency.merge(curr, bal.getTotalDebit() != null ? bal.getTotalDebit() : BigDecimal.ZERO, BigDecimal::add);
                creditsByCurrency.merge(curr, bal.getTotalCredit() != null ? bal.getTotalCredit() : BigDecimal.ZERO, BigDecimal::add);
            }

            for (String curr : debitsByCurrency.keySet()) {
                BigDecimal debits = debitsByCurrency.getOrDefault(curr, BigDecimal.ZERO);
                BigDecimal credits = creditsByCurrency.getOrDefault(curr, BigDecimal.ZERO);
                if (debits.compareTo(credits) != 0) {
                    checksFailed++;
                    discoveredDiscrepancies.add(buildDiscrepancy(
                            run,
                            LedgerDiscrepancyCategory.TRIAL_BALANCE_IMBALANCE,
                            LedgerDiscrepancySeverity.CRITICAL,
                            FinancialRecordType.ACCOUNT_BALANCE,
                            "TRIAL-BALANCE-" + curr + (companyId != null ? "-COMP-" + companyId : "-GLOBAL"),
                            "Total debits must equal total credits in currency " + curr,
                            "Total Debits: " + debits + ", Total Credits: " + credits,
                            debits.subtract(credits).abs(),
                            curr,
                            companyId
                    ));
                } else {
                    checksPassed++;
                }
            }
        }

        // Persist Discrepancies with Fingerprint Deduping
        int newDiscrepanciesCount = 0;
        for (ReferralLedgerDiscrepancyEntity disc : discoveredDiscrepancies) {
            Optional<ReferralLedgerDiscrepancyEntity> existingOpt = discrepancyRepository.findByFingerprintAndStatusNotIn(
                    disc.getFingerprint(),
                    List.of(LedgerDiscrepancyStatus.RESOLVED, LedgerDiscrepancyStatus.VALID_EXCEPTION)
            );

            if (existingOpt.isPresent()) {
                ReferralLedgerDiscrepancyEntity existing = existingOpt.get();
                existing.setLastDetectedAt(LocalDateTime.now());
                existing.setObservedCondition(disc.getObservedCondition());
                existing.setDiscrepancyAmount(disc.getDiscrepancyAmount());
                existing.setReconciliationRun(run);
                discrepancyRepository.save(existing);
                newDiscrepanciesCount++;
            } else {
                disc = discrepancyRepository.save(disc);
                newDiscrepanciesCount++;
            }
        }

        run.setRecordsExamined(recordsExamined);
        run.setChecksPassed(checksPassed);
        run.setChecksFailed(checksFailed);
        run.setDiscrepanciesDetected(newDiscrepanciesCount);
    }

    private ReferralLedgerDiscrepancyEntity buildDiscrepancy(
            ReferralLedgerReconciliationRunEntity run,
            LedgerDiscrepancyCategory category,
            LedgerDiscrepancySeverity severity,
            FinancialRecordType recordType,
            String recordId,
            String expected,
            String observed,
            BigDecimal amount,
            String currency,
            Long companyId
    ) {
        String fingerprint = category.name() + ":" + recordType.name() + ":" + recordId + ":" + (companyId != null ? companyId : "GLOBAL");
        String discRef = "LDSC-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        return ReferralLedgerDiscrepancyEntity.builder()
                .discrepancyReference(discRef)
                .fingerprint(fingerprint)
                .reconciliationRun(run)
                .companyId(companyId)
                .category(category)
                .severity(severity)
                .financialRecordType(recordType)
                .financialRecordId(recordId)
                .expectedCondition(expected)
                .observedCondition(observed)
                .discrepancyAmount(amount)
                .currency(currency != null ? currency : "USD")
                .status(LedgerDiscrepancyStatus.NEWLY_DETECTED)
                .firstDetectedAt(LocalDateTime.now())
                .lastDetectedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerReconciliationRunDto getRunByReference(String runReference, Authentication authentication) {
        ReferralLedgerReconciliationRunEntity run = runRepository.findByRunReference(runReference)
                .orElseThrow(() -> new ResourceNotFoundException("Reconciliation run not found: " + runReference));

        validateAccess(run.getCompanyId(), run.getScope(), authentication);
        return mapToRunDto(run);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LedgerReconciliationRunDto> searchRuns(
            Long companyId,
            LedgerReconciliationRunStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        if (companyId != null) {
            validateCompanyAccess(companyId, authentication);
        } else {
            validatePlatformAdmin(authentication);
        }
        return runRepository.searchRuns(companyId, status, pageable).map(this::mapToRunDto);
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerDiscrepancyDto getDiscrepancyByReference(String discrepancyReference, Authentication authentication) {
        ReferralLedgerDiscrepancyEntity discrepancy = discrepancyRepository.findByDiscrepancyReference(discrepancyReference)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyReference));

        if (discrepancy.getCompanyId() != null) {
            validateCompanyAccess(discrepancy.getCompanyId(), authentication);
        } else {
            validatePlatformAdmin(authentication);
        }

        return mapToDiscrepancyDto(discrepancy);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LedgerDiscrepancyDto> searchDiscrepancies(
            Long companyId,
            LedgerDiscrepancyCategory category,
            LedgerDiscrepancyStatus status,
            LedgerDiscrepancySeverity severity,
            Pageable pageable,
            Authentication authentication
    ) {
        if (companyId != null) {
            validateCompanyAccess(companyId, authentication);
        } else {
            validatePlatformAdmin(authentication);
        }

        return discrepancyRepository.searchDiscrepancies(companyId, category, status, severity, pageable)
                .map(this::mapToDiscrepancyDto);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LedgerDiscrepancyDto investigateDiscrepancy(String discrepancyReference, InvestigateDiscrepancyRequest request, Authentication authentication) {
        ReferralLedgerDiscrepancyEntity discrepancy = discrepancyRepository.findByDiscrepancyReference(discrepancyReference)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyReference));

        if (discrepancy.getCompanyId() != null) {
            validateCompanyAccess(discrepancy.getCompanyId(), authentication);
        } else {
            validatePlatformAdmin(authentication);
        }

        Long actorId = resolveUserId(authentication);
        LedgerDiscrepancyStatus oldStatus = discrepancy.getStatus();

        if (request.getStatus() == LedgerDiscrepancyStatus.RESOLVED) {
            throw new BadRequestException("Discrepancies cannot be marked RESOLVED through investigate. Use the verify-resolution workflow to verify resolution against authoritative data.");
        }

        discrepancy.setStatus(request.getStatus());
        if (request.getInvestigationNotes() != null) {
            discrepancy.setInvestigationNotes(request.getInvestigationNotes());
        }
        if (request.getResolutionReference() != null) {
            discrepancy.setResolutionReference(request.getResolutionReference());
        }

        discrepancy = discrepancyRepository.save(discrepancy);

        ReferralLedgerDiscrepancyAuditLogEntity audit = ReferralLedgerDiscrepancyAuditLogEntity.builder()
                .discrepancyId(discrepancy.getId())
                .action("INVESTIGATION_UPDATE")
                .previousStatus(oldStatus)
                .newStatus(request.getStatus())
                .performedByUserId(actorId)
                .notes(request.getInvestigationNotes())
                .build();
        discrepancyAuditLogRepository.save(audit);

        return mapToDiscrepancyDto(discrepancy);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LedgerDiscrepancyDto verifyAndResolveDiscrepancy(String discrepancyReference, VerifyResolutionRequest request, Authentication authentication) {
        ReferralLedgerDiscrepancyEntity discrepancy = discrepancyRepository.findByDiscrepancyReference(discrepancyReference)
                .orElseThrow(() -> new ResourceNotFoundException("Discrepancy not found: " + discrepancyReference));

        if (discrepancy.getCompanyId() != null) {
            validateCompanyAccess(discrepancy.getCompanyId(), authentication);
        } else {
            validatePlatformAdmin(authentication);
        }

        Long actorId = resolveUserId(authentication);

        // Authoritative Recheck Verification: Only resolve if the underlying condition is actually satisfied now!
        boolean isNowResolved = evaluateSpecificConditionSatisfied(discrepancy);
        if (!isNowResolved) {
            throw new BadRequestException("Verification failed: The discrepancy condition is still present in the authoritative accounting records. Discrepancy cannot be marked as RESOLVED.");
        }

        LedgerDiscrepancyStatus oldStatus = discrepancy.getStatus();
        discrepancy.setStatus(LedgerDiscrepancyStatus.RESOLVED);
        discrepancy.setResolvedAt(LocalDateTime.now());
        discrepancy.setResolvedByUserId(actorId);
        if (request != null && request.getNotes() != null) {
            discrepancy.setInvestigationNotes(
                    (discrepancy.getInvestigationNotes() != null ? discrepancy.getInvestigationNotes() + "\n" : "") +
                            "[Resolution Verified]: " + request.getNotes()
            );
        }

        discrepancy = discrepancyRepository.save(discrepancy);

        ReferralLedgerDiscrepancyAuditLogEntity audit = ReferralLedgerDiscrepancyAuditLogEntity.builder()
                .discrepancyId(discrepancy.getId())
                .action("RESOLUTION_VERIFIED")
                .previousStatus(oldStatus)
                .newStatus(LedgerDiscrepancyStatus.RESOLVED)
                .performedByUserId(actorId)
                .notes(request != null ? request.getNotes() : "Resolution verified through authoritative recheck")
                .build();
        discrepancyAuditLogRepository.save(audit);

        return mapToDiscrepancyDto(discrepancy);
    }

    private boolean evaluateSpecificConditionSatisfied(ReferralLedgerDiscrepancyEntity discrepancy) {
        switch (discrepancy.getCategory()) {
            case JOURNAL_IMBALANCE:
            case SUSPECTED_IMMUTABLE_ALTERATION: {
                Optional<ReferralLedgerJournalEntity> jOpt = journalRepository.findByJournalNumber(discrepancy.getFinancialRecordId());
                if (jOpt.isEmpty()) return false;
                ReferralLedgerJournalEntity j = jOpt.get();
                if (j.getTotalDebitAmount().compareTo(j.getTotalCreditAmount()) != 0) return false;
                List<ReferralLedgerEntryEntity> entries = entryRepository.findByJournalIdOrderByEntrySequenceAsc(j.getId());
                if (entries == null || entries.size() < 2) return false;
                BigDecimal debits = entries.stream().filter(e -> e.getDirection() == EntryDirection.DEBIT).map(ReferralLedgerEntryEntity::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal credits = entries.stream().filter(e -> e.getDirection() == EntryDirection.CREDIT).map(ReferralLedgerEntryEntity::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
                return debits.compareTo(j.getTotalDebitAmount()) == 0 && credits.compareTo(j.getTotalCreditAmount()) == 0;
            }
            case MISSING_REQUIRED_JOURNAL: {
                if (discrepancy.getFinancialRecordType() == FinancialRecordType.ESCROW_ALLOCATION) {
                    Optional<ReferralRewardEscrowAllocationEntity> allocOpt = escrowAllocationRepository.findByAllocationReference(discrepancy.getFinancialRecordId());
                    if (allocOpt.isEmpty()) return false;
                    ReferralRewardEscrowAllocationEntity alloc = allocOpt.get();
                    if (alloc.getLedgerJournalId() == null && alloc.getLedgerJournalNumber() == null) return false;
                    return alloc.getLedgerJournalId() != null
                            ? journalRepository.existsById(alloc.getLedgerJournalId())
                            : journalRepository.findByJournalNumber(alloc.getLedgerJournalNumber()).isPresent();
                }
                return false;
            }
            case ESCROW_PAYABLE_INCONSISTENCY: {
                if (discrepancy.getFinancialRecordType() == FinancialRecordType.ESCROW_ALLOCATION) {
                    Optional<ReferralRewardEscrowAllocationEntity> allocOpt = escrowAllocationRepository.findByAllocationReference(discrepancy.getFinancialRecordId());
                    if (allocOpt.isEmpty()) return false;
                    ReferralRewardEscrowAllocationEntity alloc = allocOpt.get();
                    if (alloc.getStatus() == EscrowAllocationStatus.FORFEITED) {
                        Optional<ReferralLedgerJournalEntity> jOpt = alloc.getLedgerJournalId() != null
                                ? journalRepository.findById(alloc.getLedgerJournalId())
                                : journalRepository.findByJournalNumber(alloc.getLedgerJournalNumber());
                        return jOpt.isPresent() && jOpt.get().getPostingStatus() == PostingStatus.COMPENSATED;
                    }
                }
                return true;
            }
            case INVALID_COMPENSATING_TRANSACTION: {
                Optional<ReferralLedgerJournalEntity> jOpt = journalRepository.findByJournalNumber(discrepancy.getFinancialRecordId());
                if (jOpt.isEmpty()) return false;
                ReferralLedgerJournalEntity j = jOpt.get();
                if (j.getReversalOfJournalId() == null) return false;
                Optional<ReferralLedgerJournalEntity> origOpt = journalRepository.findById(j.getReversalOfJournalId());
                return origOpt.isPresent() && origOpt.get().getPostingStatus() == PostingStatus.COMPENSATED && j.getId().equals(origOpt.get().getReversedByJournalId());
            }
            case TRIAL_BALANCE_IMBALANCE: {
                List<ReferralLedgerEntryRepository.AccountBalanceProjection> balances = (discrepancy.getCompanyId() != null)
                        ? entryRepository.calculatePostedBalancesByCompany(discrepancy.getCompanyId())
                        : entryRepository.calculatePostedBalancesAll();
                BigDecimal totalD = BigDecimal.ZERO;
                BigDecimal totalC = BigDecimal.ZERO;
                for (ReferralLedgerEntryRepository.AccountBalanceProjection b : balances) {
                    if (b.getCurrency().equalsIgnoreCase(discrepancy.getCurrency())) {
                        totalD = totalD.add(b.getTotalDebit() != null ? b.getTotalDebit() : BigDecimal.ZERO);
                        totalC = totalC.add(b.getTotalCredit() != null ? b.getTotalCredit() : BigDecimal.ZERO);
                    }
                }
                return totalD.compareTo(totalC) == 0;
            }
            default:
                return true;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public TrialBalanceReportDto generateTrialBalance(Long companyId, String currency, Authentication authentication) {
        if (companyId != null) {
            validateCompanyAccess(companyId, authentication);
        } else {
            validatePlatformAdmin(authentication);
        }

        String targetCurrency = (currency != null && !currency.isBlank()) ? currency.toUpperCase() : "USD";

        List<ReferralLedgerEntryRepository.AccountBalanceProjection> projections = (companyId != null)
                ? entryRepository.calculatePostedBalancesByCompany(companyId)
                : entryRepository.calculatePostedBalancesAll();

        BigDecimal totalDebits = BigDecimal.ZERO;
        BigDecimal totalCredits = BigDecimal.ZERO;
        List<TrialBalanceAccountLineDto> lines = new ArrayList<>();

        for (ReferralLedgerEntryRepository.AccountBalanceProjection proj : projections) {
            if (!targetCurrency.equalsIgnoreCase(proj.getCurrency())) {
                continue;
            }

            BigDecimal debit = proj.getTotalDebit() != null ? proj.getTotalDebit() : BigDecimal.ZERO;
            BigDecimal credit = proj.getTotalCredit() != null ? proj.getTotalCredit() : BigDecimal.ZERO;

            totalDebits = totalDebits.add(debit);
            totalCredits = totalCredits.add(credit);

            // Determine normal balance
            Optional<ReferralLedgerAccountEntity> acctOpt = accountRepository.findFirstByAccountCode(proj.getAccountCode());
            AccountType acctType = acctOpt.map(ReferralLedgerAccountEntity::getAccountType).orElse(AccountType.ASSET);
            BigDecimal netBalance;
            boolean isNormal;

            if (acctType == AccountType.ASSET || acctType == AccountType.EXPENSE) {
                netBalance = debit.subtract(credit);
                isNormal = netBalance.compareTo(BigDecimal.ZERO) >= 0;
            } else {
                netBalance = credit.subtract(debit);
                isNormal = netBalance.compareTo(BigDecimal.ZERO) >= 0;
            }

            lines.add(TrialBalanceAccountLineDto.builder()
                    .accountCode(proj.getAccountCode())
                    .accountName(proj.getAccountName())
                    .accountType(acctType.name())
                    .currency(targetCurrency)
                    .totalDebit(debit)
                    .totalCredit(credit)
                    .netBalance(netBalance)
                    .isNormalBalance(isNormal)
                    .build());
        }

        boolean balanced = totalDebits.compareTo(totalCredits) == 0;

        return TrialBalanceReportDto.builder()
                .companyId(companyId)
                .currency(targetCurrency)
                .totalDebits(totalDebits)
                .totalCredits(totalCredits)
                .difference(totalDebits.subtract(totalCredits).abs())
                .isBalanced(balanced)
                .generatedAt(LocalDateTime.now())
                .accounts(lines)
                .build();
    }

    // ── Authorization & Mapping Helpers ──

    private void validateAccess(Long companyId, LedgerReconciliationScope scope, Authentication authentication) {
        if (scope == LedgerReconciliationScope.GLOBAL) {
            validatePlatformAdmin(authentication);
        } else {
            if (companyId == null) {
                throw new BadRequestException("companyId is required for COMPANY_SPECIFIC scope");
            }
            validateCompanyAccess(companyId, authentication);
        }
    }

    private void validatePlatformAdmin(Authentication authentication) {
        if (authentication == null) {
            throw new UnauthorizedException("Authentication required");
        }
        boolean isPlatformAdmin = authentication.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        if (!isPlatformAdmin) {
            throw new AccessDeniedException("Access denied: platform administration privileges required for global reconciliation");
        }
    }

    private void validateCompanyAccess(Long companyId, Authentication authentication) {
        if (authentication == null) {
            throw new UnauthorizedException("Authentication required");
        }

        boolean isPlatformAdmin = authentication.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        if (isPlatformAdmin) {
            return;
        }

        String username = authentication.getName();
        User user = userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not found: " + username));

        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .orElseThrow(() -> new AccessDeniedException("User is not a member of this company"));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("User is not an active member of this company");
        }

        if (member.getRole() != CompanyRole.COMPANY_ADMIN && member.getRole() != CompanyRole.COMPANY_OWNER) {
            throw new AccessDeniedException("Access denied: COMPANY_ADMIN or COMPANY_OWNER role required for financial reconciliation");
        }
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null) return null;
        return userRepository.findByEmail(authentication.getName()).map(User::getId).orElse(null);
    }

    private LedgerReconciliationRunDto mapToRunDto(ReferralLedgerReconciliationRunEntity entity) {
        return LedgerReconciliationRunDto.builder()
                .id(entity.getId())
                .runReference(entity.getRunReference())
                .reconciliationType(entity.getReconciliationType())
                .scope(entity.getScope())
                .companyId(entity.getCompanyId())
                .status(entity.getStatus())
                .recordsExamined(entity.getRecordsExamined())
                .discrepanciesDetected(entity.getDiscrepanciesDetected())
                .checksPassed(entity.getChecksPassed())
                .checksFailed(entity.getChecksFailed())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .initiatedByUserId(entity.getInitiatedByUserId())
                .triggerType(entity.getTriggerType())
                .periodStart(entity.getPeriodStart())
                .periodEnd(entity.getPeriodEnd())
                .summaryNotes(entity.getSummaryNotes())
                .failureReason(entity.getFailureReason())
                .idempotencyKey(entity.getIdempotencyKey())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private LedgerDiscrepancyDto mapToDiscrepancyDto(ReferralLedgerDiscrepancyEntity entity) {
        return LedgerDiscrepancyDto.builder()
                .id(entity.getId())
                .discrepancyReference(entity.getDiscrepancyReference())
                .fingerprint(entity.getFingerprint())
                .reconciliationRunId(entity.getReconciliationRun() != null ? entity.getReconciliationRun().getId() : null)
                .runReference(entity.getReconciliationRun() != null ? entity.getReconciliationRun().getRunReference() : null)
                .companyId(entity.getCompanyId())
                .category(entity.getCategory())
                .severity(entity.getSeverity())
                .financialRecordType(entity.getFinancialRecordType())
                .financialRecordId(entity.getFinancialRecordId())
                .expectedCondition(entity.getExpectedCondition())
                .observedCondition(entity.getObservedCondition())
                .discrepancyAmount(entity.getDiscrepancyAmount())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .resolutionReference(entity.getResolutionReference())
                .investigationNotes(entity.getInvestigationNotes())
                .firstDetectedAt(entity.getFirstDetectedAt())
                .lastDetectedAt(entity.getLastDetectedAt())
                .resolvedAt(entity.getResolvedAt())
                .resolvedByUserId(entity.getResolvedByUserId())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

