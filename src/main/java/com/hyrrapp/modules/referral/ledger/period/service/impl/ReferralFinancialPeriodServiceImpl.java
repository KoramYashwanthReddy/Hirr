package com.hyrrapp.modules.referral.ledger.period.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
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
import com.hyrrapp.modules.referral.ledger.period.dto.*;
import com.hyrrapp.modules.referral.ledger.period.entity.*;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import com.hyrrapp.modules.referral.ledger.period.enums.HistoricalVerificationOutcome;
import com.hyrrapp.modules.referral.ledger.period.enums.LedgerSnapshotStatus;
import com.hyrrapp.modules.referral.ledger.period.repository.*;
import com.hyrrapp.modules.referral.ledger.period.service.ReferralFinancialPeriodService;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.InitiateLedgerReconciliationRequest;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.LedgerReconciliationRunDto;
import com.hyrrapp.modules.referral.ledger.reconciliation.entity.ReferralLedgerDiscrepancyEntity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.*;
import com.hyrrapp.modules.referral.ledger.reconciliation.repository.ReferralLedgerDiscrepancyRepository;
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
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralFinancialPeriodServiceImpl implements ReferralFinancialPeriodService {

    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ReferralFinancialPeriodRepository periodRepository;
    private final ReferralLedgerPeriodSnapshotRepository snapshotRepository;
    private final ReferralLedgerAccountBalanceSnapshotRepository accountSnapshotRepository;
    private final ReferralHistoricalBalanceVerificationRepository verificationRepository;
    private final ReferralFinancialPeriodAuditLogRepository auditLogRepository;

    private final ReferralLedgerJournalRepository journalRepository;
    private final ReferralLedgerEntryRepository entryRepository;
    private final ReferralLedgerAccountRepository accountRepository;
    private final ReferralRewardEscrowAllocationRepository escrowAllocationRepository;
    private final ReferralPendingPayableRepository pendingPayableRepository;
    private final ReferralRewardCompensationRecordRepository compensationRecordRepository;
    private final ReferralLedgerDiscrepancyRepository discrepancyRepository;
    private final ReferralLedgerReconciliationService reconciliationService;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FinancialPeriodDto createFinancialPeriod(CreateFinancialPeriodRequest request, Authentication authentication) {
        validateAccess(request.getCompanyId(), authentication);
        Long actorId = resolveUserId(authentication);

        if (request.getPeriodStart() == null || request.getPeriodEnd() == null
                || !request.getPeriodStart().isBefore(request.getPeriodEnd())) {
            throw new BadRequestException("periodStart must be strictly before periodEnd");
        }

        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank())
                ? request.getCurrency().trim().toUpperCase() : "USD";

        String idempotencyKey = request.getIdempotencyKey();
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<ReferralFinancialPeriodEntity> existing = periodRepository.findByIdempotencyKey(idempotencyKey.trim());
            if (existing.isPresent()) {
                log.info("Financial period with idempotency key {} already exists. Returning existing period.", idempotencyKey);
                return mapToPeriodDto(existing.get());
            }
        } else {
            idempotencyKey = "FPER-IDEM-" + UUID.randomUUID();
        }

        boolean overlaps = periodRepository.existsOverlappingPeriod(
                request.getCompanyId(), currency, request.getPeriodStart(), request.getPeriodEnd());
        if (overlaps) {
            throw new BadRequestException("An overlapping financial period already exists for this company and currency");
        }

        String periodRef = "FPER-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ReferralFinancialPeriodEntity entity = ReferralFinancialPeriodEntity.builder()
                .periodReference(periodRef)
                .companyId(request.getCompanyId())
                .periodName(request.getPeriodName().trim())
                .periodType(request.getPeriodType())
                .periodStart(request.getPeriodStart())
                .periodEnd(request.getPeriodEnd())
                .currency(currency)
                .status(FinancialPeriodStatus.OPEN)
                .closingNotes(request.getClosingNotes())
                .idempotencyKey(idempotencyKey)
                .latestSnapshotVersion(0)
                .build();

        entity = periodRepository.save(entity);
        recordAuditLog(entity.getId(), "PERIOD_CREATED", null, FinancialPeriodStatus.OPEN, actorId,
                "Created financial period " + entity.getPeriodName());

        return mapToPeriodDto(entity);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LedgerPeriodSnapshotDto closeFinancialPeriod(String periodReference, CloseFinancialPeriodRequest request, Authentication authentication) {
        ReferralFinancialPeriodEntity period = periodRepository.findWithLockByPeriodReference(periodReference)
                .orElseThrow(() -> new ResourceNotFoundException("Financial period not found: " + periodReference));

        validateAccess(period.getCompanyId(), authentication);
        Long actorId = resolveUserId(authentication);

        // Idempotent handling if already CLOSED
        if (period.getStatus() == FinancialPeriodStatus.CLOSED) {
            log.info("Financial period {} is already CLOSED. Returning finalized snapshot.", periodReference);
            ReferralLedgerPeriodSnapshotEntity existingSnap = snapshotRepository
                    .findByFinancialPeriodIdAndStatus(period.getId(), LedgerSnapshotStatus.FINALIZED)
                    .orElseThrow(() -> new IllegalStateException("Closed period " + periodReference + " is missing its finalized snapshot"));
            return mapToSnapshotDto(existingSnap, period.getPeriodReference());
        }

        if (period.getStatus() == FinancialPeriodStatus.CLOSING) {
            throw new IllegalStateException("Financial period " + periodReference + " is currently in CLOSING state");
        }

        FinancialPeriodStatus previousStatus = period.getStatus();
        period.setStatus(FinancialPeriodStatus.CLOSING);
        if (request != null && request.getClosingNotes() != null) {
            period.setClosingNotes(request.getClosingNotes());
        }
        periodRepository.save(period);
        recordAuditLog(period.getId(), "CLOSE_INITIATED", previousStatus, FinancialPeriodStatus.CLOSING, actorId,
                request != null ? request.getClosingNotes() : "Initiated period closing");

        // 1. Run reconciliation & pre-close invariant validations
        LedgerReconciliationRunDto reconRun = null;
        try {
            InitiateLedgerReconciliationRequest reconReq = InitiateLedgerReconciliationRequest.builder()
                    .companyId(period.getCompanyId())
                    .scope(period.getCompanyId() != null ? LedgerReconciliationScope.COMPANY_SPECIFIC : LedgerReconciliationScope.GLOBAL)
                    .reconciliationType(LedgerReconciliationType.FULL_END_TO_END)
                    .periodStart(period.getPeriodStart())
                    .periodEnd(period.getPeriodEnd())
                    .summaryNotes("Pre-close reconciliation for period " + period.getPeriodReference())
                    .build();
            reconRun = reconciliationService.initiateReconciliation(reconReq, authentication);
            period.setClosingReconciliationRunId(reconRun.getId());
        } catch (Exception ex) {
            log.warn("Pre-close reconciliation run encountered error for period {}: {}", periodReference, ex.getMessage());
        }

        // 2. Validate period journals and check for unresolved critical/high discrepancies
        List<String> validationErrors = validatePeriodInvariants(period);

        boolean allowException = request != null && Boolean.TRUE.equals(request.getAllowCloseWithException());
        if (!validationErrors.isEmpty()) {
            if (!allowException) {
                String failureMsg = "Period closing validation failed: " + String.join("; ", validationErrors);
                period.setStatus(FinancialPeriodStatus.CLOSE_FAILED);
                period.setFailureReason(failureMsg);
                periodRepository.save(period);
                recordAuditLog(period.getId(), "CLOSE_FAILED", FinancialPeriodStatus.CLOSING, FinancialPeriodStatus.CLOSE_FAILED, actorId, failureMsg);
                throw new BadRequestException(failureMsg);
            } else {
                // Exception override requires platform admin and explicit authorization reference
                validatePlatformAdmin(authentication);
                if (request.getExceptionAuthorizationReference() == null || request.getExceptionAuthorizationReference().isBlank()) {
                    throw new BadRequestException("exceptionAuthorizationReference is required when closing a period with allowCloseWithException=true");
                }
                recordAuditLog(period.getId(), "CLOSE_EXCEPTION_AUTHORIZED", FinancialPeriodStatus.CLOSING, FinancialPeriodStatus.CLOSING, actorId,
                        "Authorized close with exception ref " + request.getExceptionAuthorizationReference() + ". Warnings: " + String.join("; ", validationErrors));
            }
        }

        // 3. Supersede any previous finalized snapshot if reopening & re-closing
        snapshotRepository.findByFinancialPeriodIdAndStatus(period.getId(), LedgerSnapshotStatus.FINALIZED)
                .ifPresent(prevSnap -> {
                    prevSnap.setStatus(LedgerSnapshotStatus.SUPERSEDED);
                    snapshotRepository.save(prevSnap);
                });

        int nextVersion = (period.getLatestSnapshotVersion() != null ? period.getLatestSnapshotVersion() : 0) + 1;

        // 4. Calculate immutable snapshot balances from authoritative ledger
        CalculatedPeriodData calc = calculatePeriodBalances(period, nextVersion);

        String snapRef = "LSNAP-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ReferralLedgerPeriodSnapshotEntity snapshot = ReferralLedgerPeriodSnapshotEntity.builder()
                .snapshotReference(snapRef)
                .financialPeriodId(period.getId())
                .companyId(period.getCompanyId())
                .currency(period.getCurrency())
                .snapshotVersion(nextVersion)
                .status(LedgerSnapshotStatus.FINALIZED)
                .periodStart(period.getPeriodStart())
                .periodEnd(period.getPeriodEnd())
                .openingTotalDebit(calc.openingTotalDebit)
                .openingTotalCredit(calc.openingTotalCredit)
                .periodTotalDebit(calc.periodTotalDebit)
                .periodTotalCredit(calc.periodTotalCredit)
                .closingTotalDebit(calc.closingTotalDebit)
                .closingTotalCredit(calc.closingTotalCredit)
                .journalCount(calc.journalCount)
                .entryCount(calc.entryCount)
                .activeEscrowBalance(calc.activeEscrowBalance)
                .pendingPayableBalance(calc.pendingPayableBalance)
                .compensatedAmountTotal(calc.compensatedAmountTotal)
                .reconciliationRunId(period.getClosingReconciliationRunId())
                .integrityHash(calc.integrityHash)
                .createdByUserId(actorId)
                .finalizedAt(LocalDateTime.now())
                .build();

        for (ReferralLedgerAccountBalanceSnapshotEntity line : calc.accountLines) {
            line.setPeriodSnapshot(snapshot);
            line.setFinancialPeriodId(period.getId());
            snapshot.getAccountBalances().add(line);
        }

        snapshot = snapshotRepository.save(snapshot);

        // 5. Finalize period state to CLOSED
        period.setStatus(FinancialPeriodStatus.CLOSED);
        period.setClosedAt(LocalDateTime.now());
        period.setClosedByUserId(actorId);
        period.setLatestSnapshotId(snapshot.getId());
        period.setLatestSnapshotVersion(nextVersion);
        period.setFailureReason(null);
        periodRepository.save(period);

        recordAuditLog(period.getId(), "CLOSE_COMPLETED", FinancialPeriodStatus.CLOSING, FinancialPeriodStatus.CLOSED, actorId,
                "Finalized snapshot " + snapRef + " (v" + nextVersion + ") with integrity hash " + calc.integrityHash);

        return mapToSnapshotDto(snapshot, period.getPeriodReference());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FinancialPeriodDto reopenFinancialPeriod(String periodReference, ReopenFinancialPeriodRequest request, Authentication authentication) {
        validatePlatformAdmin(authentication);
        Long actorId = resolveUserId(authentication);

        ReferralFinancialPeriodEntity period = periodRepository.findWithLockByPeriodReference(periodReference)
                .orElseThrow(() -> new ResourceNotFoundException("Financial period not found: " + periodReference));

        if (period.getStatus() != FinancialPeriodStatus.CLOSED) {
            throw new BadRequestException("Only a CLOSED financial period can be reopened. Current status: " + period.getStatus());
        }

        if (request == null || request.getReopenReason() == null || request.getReopenReason().isBlank()) {
            throw new BadRequestException("A valid reopenReason is required to reopen a closed financial period");
        }

        period.setStatus(FinancialPeriodStatus.REOPENED);
        period.setReopenedAt(LocalDateTime.now());
        period.setReopenedByUserId(actorId);
        period.setReopenReason(request.getReopenReason().trim());
        period = periodRepository.save(period);

        recordAuditLog(period.getId(), "PERIOD_REOPENED", FinancialPeriodStatus.CLOSED, FinancialPeriodStatus.REOPENED, actorId,
                "Reopened period. Reason: " + request.getReopenReason() +
                        (request.getAuthorizationReference() != null ? " (AuthRef: " + request.getAuthorizationReference() + ")" : ""));

        return mapToPeriodDto(period);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HistoricalBalanceVerificationDto verifyHistoricalBalance(String periodReference, VerifyHistoricalBalanceRequest request, Authentication authentication) {
        ReferralFinancialPeriodEntity period = periodRepository.findByPeriodReference(periodReference)
                .orElseThrow(() -> new ResourceNotFoundException("Financial period not found: " + periodReference));

        validateAccess(period.getCompanyId(), authentication);
        Long actorId = resolveUserId(authentication);

        List<ReferralLedgerPeriodSnapshotEntity> snapshots = snapshotRepository.findByFinancialPeriodIdOrderBySnapshotVersionDesc(period.getId());
        if (snapshots.isEmpty()) {
            throw new BadRequestException("No historical snapshot exists for period " + periodReference);
        }

        ReferralLedgerPeriodSnapshotEntity targetSnapshot;
        if (request != null && request.getSnapshotVersion() != null) {
            targetSnapshot = snapshots.stream()
                    .filter(s -> s.getSnapshotVersion().equals(request.getSnapshotVersion()))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Snapshot version " + request.getSnapshotVersion() + " not found for period " + periodReference));
        } else {
            targetSnapshot = snapshots.stream()
                    .filter(s -> s.getStatus() == LedgerSnapshotStatus.FINALIZED)
                    .findFirst()
                    .orElse(snapshots.get(0));
        }

        // Recalculate independently from authoritative ledger records
        CalculatedPeriodData recalc = calculatePeriodBalances(period, targetSnapshot.getSnapshotVersion());
        List<String> periodValidationErrors = validateHistoricalJournalsOnly(period);

        boolean openingMatches = recalc.openingTotalDebit.compareTo(targetSnapshot.getOpeningTotalDebit()) == 0
                && recalc.openingTotalCredit.compareTo(targetSnapshot.getOpeningTotalCredit()) == 0;
        boolean periodMatches = recalc.periodTotalDebit.compareTo(targetSnapshot.getPeriodTotalDebit()) == 0
                && recalc.periodTotalCredit.compareTo(targetSnapshot.getPeriodTotalCredit()) == 0;
        boolean closingMatches = recalc.closingTotalDebit.compareTo(targetSnapshot.getClosingTotalDebit()) == 0
                && recalc.closingTotalCredit.compareTo(targetSnapshot.getClosingTotalCredit()) == 0;
        boolean countsMatch = recalc.journalCount == targetSnapshot.getJournalCount()
                && recalc.entryCount == targetSnapshot.getEntryCount();
        boolean hashMatches = recalc.integrityHash.equals(targetSnapshot.getIntegrityHash());

        // Compare individual account lines
        List<ReferralLedgerAccountBalanceSnapshotEntity> storedLines = accountSnapshotRepository
                .findByPeriodSnapshotIdOrderByAccountCodeAsc(targetSnapshot.getId());
        if (storedLines.isEmpty() && targetSnapshot.getAccountBalances() != null) {
            storedLines = targetSnapshot.getAccountBalances();
        }

        Map<String, ReferralLedgerAccountBalanceSnapshotEntity> storedByCode = new HashMap<>();
        for (ReferralLedgerAccountBalanceSnapshotEntity line : storedLines) {
            storedByCode.put(line.getAccountCode(), line);
        }

        int accountsVerified = 0;
        int accountsMismatched = 0;
        List<String> discrepancyMessages = new ArrayList<>(periodValidationErrors);

        Set<String> allAccountCodes = new TreeSet<>(storedByCode.keySet());
        for (ReferralLedgerAccountBalanceSnapshotEntity rLine : recalc.accountLines) {
            allAccountCodes.add(rLine.getAccountCode());
        }

        Map<String, ReferralLedgerAccountBalanceSnapshotEntity> recalcByCode = new HashMap<>();
        for (ReferralLedgerAccountBalanceSnapshotEntity rLine : recalc.accountLines) {
            recalcByCode.put(rLine.getAccountCode(), rLine);
        }

        for (String code : allAccountCodes) {
            ReferralLedgerAccountBalanceSnapshotEntity sLine = storedByCode.get(code);
            ReferralLedgerAccountBalanceSnapshotEntity rLine = recalcByCode.get(code);
            if (sLine == null || rLine == null) {
                accountsMismatched++;
                discrepancyMessages.add("Account " + code + " missing in " + (sLine == null ? "snapshot" : "recalculated ledger"));
            } else if (sLine.getClosingDebit().compareTo(rLine.getClosingDebit()) != 0
                    || sLine.getClosingCredit().compareTo(rLine.getClosingCredit()) != 0
                    || sLine.getPeriodDebit().compareTo(rLine.getPeriodDebit()) != 0
                    || sLine.getPeriodCredit().compareTo(rLine.getPeriodCredit()) != 0) {
                accountsMismatched++;
                discrepancyMessages.add("Account " + code + " balance mismatch: snapshot closing=(D:" + sLine.getClosingDebit()
                        + ", C:" + sLine.getClosingCredit() + ") vs recalculated=(D:" + rLine.getClosingDebit()
                        + ", C:" + rLine.getClosingCredit() + ")");
            } else {
                accountsVerified++;
            }
        }

        if (!openingMatches) {
            discrepancyMessages.add("Opening balance mismatch: snapshot=(D:" + targetSnapshot.getOpeningTotalDebit() + ", C:" + targetSnapshot.getOpeningTotalCredit()
                    + ") vs recalculated=(D:" + recalc.openingTotalDebit + ", C:" + recalc.openingTotalCredit + ")");
        }
        if (!periodMatches) {
            discrepancyMessages.add("Period activity mismatch: snapshot=(D:" + targetSnapshot.getPeriodTotalDebit() + ", C:" + targetSnapshot.getPeriodTotalCredit()
                    + ") vs recalculated=(D:" + recalc.periodTotalDebit + ", C:" + recalc.periodTotalCredit + ")");
        }
        if (!closingMatches) {
            discrepancyMessages.add("Closing balance mismatch: snapshot=(D:" + targetSnapshot.getClosingTotalDebit() + ", C:" + targetSnapshot.getClosingTotalCredit()
                    + ") vs recalculated=(D:" + recalc.closingTotalDebit + ", C:" + recalc.closingTotalCredit + ")");
        }
        if (!countsMatch) {
            discrepancyMessages.add("Journal/Entry count mismatch: snapshot=(" + targetSnapshot.getJournalCount() + "/" + targetSnapshot.getEntryCount()
                    + ") vs recalculated=(" + recalc.journalCount + "/" + recalc.entryCount + ")");
        }
        if (!hashMatches) {
            discrepancyMessages.add("Integrity hash mismatch: snapshot=" + targetSnapshot.getIntegrityHash() + " vs recalculated=" + recalc.integrityHash);
        }

        boolean balancesMatch = openingMatches && periodMatches && closingMatches && countsMatch && accountsMismatched == 0 && periodValidationErrors.isEmpty();
        HistoricalVerificationOutcome outcome = (balancesMatch && hashMatches)
                ? HistoricalVerificationOutcome.VERIFIED
                : HistoricalVerificationOutcome.DISCREPANCY_FOUND;

        String verRef = "HVER-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ReferralHistoricalBalanceVerificationEntity verification = ReferralHistoricalBalanceVerificationEntity.builder()
                .verificationReference(verRef)
                .financialPeriodId(period.getId())
                .periodSnapshotId(targetSnapshot.getId())
                .companyId(period.getCompanyId())
                .currency(period.getCurrency())
                .outcome(outcome)
                .recalculatedOpeningDebit(recalc.openingTotalDebit)
                .recalculatedOpeningCredit(recalc.openingTotalCredit)
                .recalculatedPeriodDebit(recalc.periodTotalDebit)
                .recalculatedPeriodCredit(recalc.periodTotalCredit)
                .recalculatedClosingDebit(recalc.closingTotalDebit)
                .recalculatedClosingCredit(recalc.closingTotalCredit)
                .recalculatedJournalCount(recalc.journalCount)
                .recalculatedEntryCount(recalc.entryCount)
                .recalculatedIntegrityHash(recalc.integrityHash)
                .hashMatches(hashMatches)
                .balancesMatch(balancesMatch)
                .accountsVerified(accountsVerified)
                .accountsMismatched(accountsMismatched)
                .discrepancyDetails(discrepancyMessages.isEmpty() ? null : String.join("; ", discrepancyMessages))
                .verifiedByUserId(actorId)
                .verifiedAt(LocalDateTime.now())
                .build();

        verification = verificationRepository.save(verification);

        recordAuditLog(period.getId(), "HISTORICAL_VERIFICATION_COMPLETED", period.getStatus(), period.getStatus(), actorId,
                "Verification " + verRef + " completed with outcome " + outcome
                        + (discrepancyMessages.isEmpty() ? "" : ": " + String.join("; ", discrepancyMessages)));

        return mapToVerificationDto(verification, period.getPeriodReference(), targetSnapshot.getSnapshotReference());
    }

    // ── Internal Validation & Calculation Helpers ──

    private List<String> validatePeriodInvariants(ReferralFinancialPeriodEntity period) {
        List<String> errors = new ArrayList<>(validateHistoricalJournalsOnly(period));

        // Check for unresolved CRITICAL or HIGH reconciliation discrepancies for this company
        if (period.getCompanyId() != null) {
            List<ReferralLedgerDiscrepancyEntity> openDiscrepancies = discrepancyRepository
                    .findByCompanyIdAndStatus(period.getCompanyId(), LedgerDiscrepancyStatus.NEWLY_DETECTED);
            for (ReferralLedgerDiscrepancyEntity d : openDiscrepancies) {
                if (d.getSeverity() == LedgerDiscrepancySeverity.CRITICAL || d.getSeverity() == LedgerDiscrepancySeverity.HIGH) {
                    errors.add("Unresolved " + d.getSeverity() + " discrepancy " + d.getDiscrepancyReference() + " (" + d.getCategory() + ")");
                }
            }
        }
        return errors;
    }

    private List<String> validateHistoricalJournalsOnly(ReferralFinancialPeriodEntity period) {
        List<String> errors = new ArrayList<>();
        List<ReferralLedgerJournalEntity> journals = (period.getCompanyId() != null)
                ? journalRepository.findByCompanyId(period.getCompanyId())
                : journalRepository.findAll();

        for (ReferralLedgerJournalEntity j : journals) {
            if (!period.getCurrency().equalsIgnoreCase(j.getCurrency())) {
                continue;
            }
            if (j.getPostingStatus() != PostingStatus.POSTED && j.getPostingStatus() != PostingStatus.COMPENSATED) {
                continue;
            }
            if (j.getPostedAt() != null && j.getPostedAt().isAfter(period.getPeriodEnd())) {
                continue;
            }

            if (j.getTotalDebitAmount() == null || j.getTotalCreditAmount() == null
                    || j.getTotalDebitAmount().compareTo(j.getTotalCreditAmount()) != 0) {
                errors.add("Journal " + j.getJournalNumber() + " header is imbalanced (D:" + j.getTotalDebitAmount() + ", C:" + j.getTotalCreditAmount() + ")");
            }

            List<ReferralLedgerEntryEntity> entries = entryRepository.findByJournalIdOrderByEntrySequenceAsc(j.getId());
            if ((entries == null || entries.isEmpty()) && j.getEntries() != null) {
                entries = j.getEntries();
            }

            if (entries == null || entries.size() < 2) {
                errors.add("Journal " + j.getJournalNumber() + " has fewer than 2 entries");
            } else {
                BigDecimal sumD = BigDecimal.ZERO;
                BigDecimal sumC = BigDecimal.ZERO;
                for (ReferralLedgerEntryEntity e : entries) {
                    if (!accountRepository.existsByAccountCode(e.getAccountCode())) {
                        errors.add("Journal " + j.getJournalNumber() + " references unregistered account " + e.getAccountCode());
                    }
                    if (e.getDirection() == EntryDirection.DEBIT) {
                        sumD = sumD.add(e.getAmount());
                    } else if (e.getDirection() == EntryDirection.CREDIT) {
                        sumC = sumC.add(e.getAmount());
                    }
                }
                if (j.getTotalDebitAmount() != null && sumD.compareTo(j.getTotalDebitAmount()) != 0) {
                    errors.add("Journal " + j.getJournalNumber() + " debit entries sum (" + sumD + ") does not match header (" + j.getTotalDebitAmount() + ")");
                }
                if (j.getTotalCreditAmount() != null && sumC.compareTo(j.getTotalCreditAmount()) != 0) {
                    errors.add("Journal " + j.getJournalNumber() + " credit entries sum (" + sumC + ") does not match header (" + j.getTotalCreditAmount() + ")");
                }
            }
        }
        return errors;
    }

    private static class AccountAccum {
        String accountCode;
        BigDecimal openingDebit = BigDecimal.ZERO;
        BigDecimal openingCredit = BigDecimal.ZERO;
        BigDecimal periodDebit = BigDecimal.ZERO;
        BigDecimal periodCredit = BigDecimal.ZERO;
        int entryCount = 0;
    }

    private static class CalculatedPeriodData {
        BigDecimal openingTotalDebit = BigDecimal.ZERO;
        BigDecimal openingTotalCredit = BigDecimal.ZERO;
        BigDecimal periodTotalDebit = BigDecimal.ZERO;
        BigDecimal periodTotalCredit = BigDecimal.ZERO;
        BigDecimal closingTotalDebit = BigDecimal.ZERO;
        BigDecimal closingTotalCredit = BigDecimal.ZERO;
        int journalCount = 0;
        int entryCount = 0;
        BigDecimal activeEscrowBalance = BigDecimal.ZERO;
        BigDecimal pendingPayableBalance = BigDecimal.ZERO;
        BigDecimal compensatedAmountTotal = BigDecimal.ZERO;
        List<ReferralLedgerAccountBalanceSnapshotEntity> accountLines = new ArrayList<>();
        String integrityHash;
    }

    private CalculatedPeriodData calculatePeriodBalances(ReferralFinancialPeriodEntity period, int snapshotVersion) {
        CalculatedPeriodData data = new CalculatedPeriodData();
        Long companyId = period.getCompanyId();
        String currency = period.getCurrency();

        List<ReferralLedgerJournalEntity> journals = (companyId != null)
                ? journalRepository.findByCompanyId(companyId)
                : journalRepository.findAll();

        Map<String, AccountAccum> accountMap = new TreeMap<>();

        for (ReferralLedgerJournalEntity j : journals) {
            if (!currency.equalsIgnoreCase(j.getCurrency())) {
                continue;
            }
            if (j.getPostingStatus() != PostingStatus.POSTED && j.getPostingStatus() != PostingStatus.COMPENSATED) {
                continue;
            }
            LocalDateTime postedAt = j.getPostedAt() != null ? j.getPostedAt() : period.getPeriodStart();
            if (postedAt.isAfter(period.getPeriodEnd())) {
                continue;
            }

            boolean isOpening = postedAt.isBefore(period.getPeriodStart());
            if (!isOpening) {
                data.journalCount++;
            }

            List<ReferralLedgerEntryEntity> entries = entryRepository.findByJournalIdOrderByEntrySequenceAsc(j.getId());
            if ((entries == null || entries.isEmpty()) && j.getEntries() != null) {
                entries = j.getEntries();
            }
            if (entries == null) {
                continue;
            }

            for (ReferralLedgerEntryEntity e : entries) {
                AccountAccum acc = accountMap.computeIfAbsent(e.getAccountCode(), k -> {
                    AccountAccum a = new AccountAccum();
                    a.accountCode = k;
                    return a;
                });

                BigDecimal amt = e.getAmount() != null ? e.getAmount() : BigDecimal.ZERO;
                if (isOpening) {
                    if (e.getDirection() == EntryDirection.DEBIT) {
                        acc.openingDebit = acc.openingDebit.add(amt);
                        data.openingTotalDebit = data.openingTotalDebit.add(amt);
                    } else if (e.getDirection() == EntryDirection.CREDIT) {
                        acc.openingCredit = acc.openingCredit.add(amt);
                        data.openingTotalCredit = data.openingTotalCredit.add(amt);
                    }
                } else {
                    data.entryCount++;
                    acc.entryCount++;
                    if (e.getDirection() == EntryDirection.DEBIT) {
                        acc.periodDebit = acc.periodDebit.add(amt);
                        data.periodTotalDebit = data.periodTotalDebit.add(amt);
                    } else if (e.getDirection() == EntryDirection.CREDIT) {
                        acc.periodCredit = acc.periodCredit.add(amt);
                        data.periodTotalCredit = data.periodTotalCredit.add(amt);
                    }
                }
            }
        }

        data.closingTotalDebit = data.openingTotalDebit.add(data.periodTotalDebit);
        data.closingTotalCredit = data.openingTotalCredit.add(data.periodTotalCredit);

        for (AccountAccum acc : accountMap.values()) {
            Optional<ReferralLedgerAccountEntity> acctOpt = accountRepository.findFirstByAccountCode(acc.accountCode);
            String acctName = acctOpt.map(ReferralLedgerAccountEntity::getAccountName).orElse("Account " + acc.accountCode);
            AccountType acctType = acctOpt.map(ReferralLedgerAccountEntity::getAccountType).orElse(AccountType.ASSET);

            BigDecimal openingNet = isDebitNormal(acctType)
                    ? acc.openingDebit.subtract(acc.openingCredit)
                    : acc.openingCredit.subtract(acc.openingDebit);
            BigDecimal periodNet = isDebitNormal(acctType)
                    ? acc.periodDebit.subtract(acc.periodCredit)
                    : acc.periodCredit.subtract(acc.periodDebit);
            BigDecimal closingDebit = acc.openingDebit.add(acc.periodDebit);
            BigDecimal closingCredit = acc.openingCredit.add(acc.periodCredit);
            BigDecimal closingNet = openingNet.add(periodNet);

            data.accountLines.add(ReferralLedgerAccountBalanceSnapshotEntity.builder()
                    .companyId(companyId)
                    .accountCode(acc.accountCode)
                    .accountName(acctName)
                    .accountType(acctType.name())
                    .currency(currency)
                    .openingDebit(acc.openingDebit)
                    .openingCredit(acc.openingCredit)
                    .openingNetBalance(openingNet)
                    .periodDebit(acc.periodDebit)
                    .periodCredit(acc.periodCredit)
                    .periodNetChange(periodNet)
                    .closingDebit(closingDebit)
                    .closingCredit(closingCredit)
                    .closingNetBalance(closingNet)
                    .entryCount(acc.entryCount)
                    .build());
        }

        // Operational balances at period end
        List<ReferralRewardEscrowAllocationEntity> allocations = (companyId != null)
                ? escrowAllocationRepository.findByCompanyId(companyId)
                : escrowAllocationRepository.findAll();
        if (allocations != null) {
            for (ReferralRewardEscrowAllocationEntity a : allocations) {
                if (!currency.equalsIgnoreCase(a.getCurrency())) continue;
                if (a.getAllocatedAt() != null && a.getAllocatedAt().isAfter(period.getPeriodEnd())) continue;
                if (a.getStatus() == EscrowAllocationStatus.ALLOCATED
                        || a.getStatus() == EscrowAllocationStatus.HELD_IN_ESCROW
                        || a.getStatus() == EscrowAllocationStatus.MATURED) {
                    data.activeEscrowBalance = data.activeEscrowBalance.add(a.getGrossAmount() != null ? a.getGrossAmount() : BigDecimal.ZERO);
                }
            }
        }

        List<ReferralPendingPayableEntity> payables = (companyId != null)
                ? pendingPayableRepository.findByCompanyId(companyId)
                : pendingPayableRepository.findAll();
        if (payables != null) {
            for (ReferralPendingPayableEntity p : payables) {
                if (!currency.equalsIgnoreCase(p.getCurrency())) continue;
                if (p.getCreatedAt() != null && p.getCreatedAt().isAfter(period.getPeriodEnd())) continue;
                if (p.getStatus() == PendingPayableStatus.PENDING_MATURATION
                        || p.getStatus() == PendingPayableStatus.READY_FOR_PAYOUT) {
                    data.pendingPayableBalance = data.pendingPayableBalance.add(p.getNetPayableAmount() != null ? p.getNetPayableAmount() : BigDecimal.ZERO);
                }
            }
        }

        List<ReferralRewardCompensationRecordEntity> compRecords = (companyId != null)
                ? compensationRecordRepository.findByCompanyId(companyId)
                : compensationRecordRepository.findAll();
        if (compRecords != null) {
            for (ReferralRewardCompensationRecordEntity c : compRecords) {
                if (!currency.equalsIgnoreCase(c.getCurrency())) continue;
                if (c.getProcessedAt() != null
                        && (c.getProcessedAt().isBefore(period.getPeriodStart()) || c.getProcessedAt().isAfter(period.getPeriodEnd()))) {
                    continue;
                }
                if (c.getDecisionOutcome() == CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED) {
                    data.compensatedAmountTotal = data.compensatedAmountTotal.add(c.getGrossAmount() != null ? c.getGrossAmount() : BigDecimal.ZERO);
                }
            }
        }

        data.integrityHash = computeIntegrityHash(period.getPeriodReference(), snapshotVersion, currency, data);
        return data;
    }

    private boolean isDebitNormal(AccountType type) {
        return type == AccountType.ASSET || type == AccountType.EXPENSE;
    }

    private String fmt(BigDecimal val) {
        return (val != null ? val : BigDecimal.ZERO).setScale(4, RoundingMode.HALF_UP).toPlainString();
    }

    private String computeIntegrityHash(String periodReference, int version, String currency, CalculatedPeriodData data) {
        StringBuilder sb = new StringBuilder();
        sb.append(periodReference).append("|")
                .append(version).append("|")
                .append(currency).append("|")
                .append(fmt(data.openingTotalDebit)).append("|")
                .append(fmt(data.openingTotalCredit)).append("|")
                .append(fmt(data.periodTotalDebit)).append("|")
                .append(fmt(data.periodTotalCredit)).append("|")
                .append(fmt(data.closingTotalDebit)).append("|")
                .append(fmt(data.closingTotalCredit)).append("|")
                .append(data.journalCount).append("|")
                .append(data.entryCount);

        for (ReferralLedgerAccountBalanceSnapshotEntity line : data.accountLines) {
            sb.append("|")
                    .append(line.getAccountCode()).append(":")
                    .append(fmt(line.getOpeningDebit())).append(":")
                    .append(fmt(line.getOpeningCredit())).append(":")
                    .append(fmt(line.getPeriodDebit())).append(":")
                    .append(fmt(line.getPeriodCredit())).append(":")
                    .append(fmt(line.getClosingDebit())).append(":")
                    .append(fmt(line.getClosingCredit()));
        }

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hashBytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute SHA-256 integrity hash", e);
        }
    }

    // ── Read & Query Operations ──

    @Override
    @Transactional(readOnly = true)
    public FinancialPeriodDto getPeriodByReference(String periodReference, Authentication authentication) {
        ReferralFinancialPeriodEntity period = periodRepository.findByPeriodReference(periodReference)
                .orElseThrow(() -> new ResourceNotFoundException("Financial period not found: " + periodReference));
        validateAccess(period.getCompanyId(), authentication);
        return mapToPeriodDto(period);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FinancialPeriodDto> searchPeriods(Long companyId, FinancialPeriodStatus status, Pageable pageable, Authentication authentication) {
        validateAccess(companyId, authentication);
        return periodRepository.searchPeriods(companyId, status, pageable).map(this::mapToPeriodDto);
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerPeriodSnapshotDto getSnapshotByReference(String snapshotReference, Authentication authentication) {
        ReferralLedgerPeriodSnapshotEntity snapshot = snapshotRepository.findBySnapshotReference(snapshotReference)
                .orElseThrow(() -> new ResourceNotFoundException("Ledger snapshot not found: " + snapshotReference));
        validateAccess(snapshot.getCompanyId(), authentication);
        String periodRef = periodRepository.findById(snapshot.getFinancialPeriodId())
                .map(ReferralFinancialPeriodEntity::getPeriodReference).orElse(null);
        return mapToSnapshotDto(snapshot, periodRef);
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerPeriodSnapshotDto getLatestSnapshotForPeriod(String periodReference, Authentication authentication) {
        ReferralFinancialPeriodEntity period = periodRepository.findByPeriodReference(periodReference)
                .orElseThrow(() -> new ResourceNotFoundException("Financial period not found: " + periodReference));
        validateAccess(period.getCompanyId(), authentication);

        ReferralLedgerPeriodSnapshotEntity snapshot = snapshotRepository
                .findByFinancialPeriodIdAndStatus(period.getId(), LedgerSnapshotStatus.FINALIZED)
                .orElseThrow(() -> new ResourceNotFoundException("No finalized snapshot found for period: " + periodReference));
        return mapToSnapshotDto(snapshot, period.getPeriodReference());
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerPeriodSnapshotDto> getSnapshotsForPeriod(String periodReference, Authentication authentication) {
        ReferralFinancialPeriodEntity period = periodRepository.findByPeriodReference(periodReference)
                .orElseThrow(() -> new ResourceNotFoundException("Financial period not found: " + periodReference));
        validateAccess(period.getCompanyId(), authentication);

        return snapshotRepository.findByFinancialPeriodIdOrderBySnapshotVersionDesc(period.getId())
                .stream()
                .map(s -> mapToSnapshotDto(s, period.getPeriodReference()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<HistoricalBalanceVerificationDto> getVerificationsForPeriod(String periodReference, Authentication authentication) {
        ReferralFinancialPeriodEntity period = periodRepository.findByPeriodReference(periodReference)
                .orElseThrow(() -> new ResourceNotFoundException("Financial period not found: " + periodReference));
        validateAccess(period.getCompanyId(), authentication);

        return verificationRepository.findByFinancialPeriodIdOrderByVerifiedAtDesc(period.getId())
                .stream()
                .map(v -> mapToVerificationDto(v, period.getPeriodReference(), null))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FinancialPeriodAuditLogDto> getAuditLogsForPeriod(String periodReference, Authentication authentication) {
        ReferralFinancialPeriodEntity period = periodRepository.findByPeriodReference(periodReference)
                .orElseThrow(() -> new ResourceNotFoundException("Financial period not found: " + periodReference));
        validateAccess(period.getCompanyId(), authentication);

        return auditLogRepository.findByFinancialPeriodIdOrderByCreatedAtDesc(period.getId())
                .stream()
                .map(a -> FinancialPeriodAuditLogDto.builder()
                        .id(a.getId())
                        .financialPeriodId(a.getFinancialPeriodId())
                        .action(a.getAction())
                        .previousStatus(a.getPreviousStatus())
                        .newStatus(a.getNewStatus())
                        .performedByUserId(a.getPerformedByUserId())
                        .notes(a.getNotes())
                        .createdAt(a.getCreatedAt())
                        .build())
                .toList();
    }

    // ── Security, Audit & Mapping Helpers ──

    private void recordAuditLog(Long periodId, String action, FinancialPeriodStatus prev, FinancialPeriodStatus next, Long actorId, String notes) {
        ReferralFinancialPeriodAuditLogEntity logEntity = ReferralFinancialPeriodAuditLogEntity.builder()
                .financialPeriodId(periodId)
                .action(action)
                .previousStatus(prev)
                .newStatus(next)
                .performedByUserId(actorId)
                .notes(notes)
                .build();
        auditLogRepository.save(logEntity);
    }

    private void validateAccess(Long companyId, Authentication authentication) {
        if (companyId == null) {
            validatePlatformAdmin(authentication);
        } else {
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
            throw new AccessDeniedException("Access denied: platform administration privileges required");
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
            throw new AccessDeniedException("Access denied: COMPANY_ADMIN or COMPANY_OWNER role required");
        }
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null) return null;
        return userRepository.findByEmail(authentication.getName()).map(User::getId).orElse(null);
    }

    private FinancialPeriodDto mapToPeriodDto(ReferralFinancialPeriodEntity entity) {
        return FinancialPeriodDto.builder()
                .id(entity.getId())
                .periodReference(entity.getPeriodReference())
                .companyId(entity.getCompanyId())
                .periodName(entity.getPeriodName())
                .periodType(entity.getPeriodType())
                .periodStart(entity.getPeriodStart())
                .periodEnd(entity.getPeriodEnd())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .closedAt(entity.getClosedAt())
                .closedByUserId(entity.getClosedByUserId())
                .reopenedAt(entity.getReopenedAt())
                .reopenedByUserId(entity.getReopenedByUserId())
                .reopenReason(entity.getReopenReason())
                .closingReconciliationRunId(entity.getClosingReconciliationRunId())
                .latestSnapshotId(entity.getLatestSnapshotId())
                .latestSnapshotVersion(entity.getLatestSnapshotVersion())
                .closingNotes(entity.getClosingNotes())
                .failureReason(entity.getFailureReason())
                .idempotencyKey(entity.getIdempotencyKey())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private LedgerPeriodSnapshotDto mapToSnapshotDto(ReferralLedgerPeriodSnapshotEntity entity, String periodReference) {
        List<ReferralLedgerAccountBalanceSnapshotEntity> lines = entity.getAccountBalances();
        if (lines == null || lines.isEmpty()) {
            lines = accountSnapshotRepository.findByPeriodSnapshotIdOrderByAccountCodeAsc(entity.getId());
        }
        List<AccountBalanceSnapshotLineDto> lineDtos = lines != null ? lines.stream()
                .map(l -> AccountBalanceSnapshotLineDto.builder()
                        .id(l.getId())
                        .accountCode(l.getAccountCode())
                        .accountName(l.getAccountName())
                        .accountType(l.getAccountType())
                        .currency(l.getCurrency())
                        .openingDebit(l.getOpeningDebit())
                        .openingCredit(l.getOpeningCredit())
                        .openingNetBalance(l.getOpeningNetBalance())
                        .periodDebit(l.getPeriodDebit())
                        .periodCredit(l.getPeriodCredit())
                        .periodNetChange(l.getPeriodNetChange())
                        .closingDebit(l.getClosingDebit())
                        .closingCredit(l.getClosingCredit())
                        .closingNetBalance(l.getClosingNetBalance())
                        .entryCount(l.getEntryCount())
                        .build())
                .toList() : Collections.emptyList();

        return LedgerPeriodSnapshotDto.builder()
                .id(entity.getId())
                .snapshotReference(entity.getSnapshotReference())
                .financialPeriodId(entity.getFinancialPeriodId())
                .periodReference(periodReference)
                .companyId(entity.getCompanyId())
                .currency(entity.getCurrency())
                .snapshotVersion(entity.getSnapshotVersion())
                .status(entity.getStatus())
                .periodStart(entity.getPeriodStart())
                .periodEnd(entity.getPeriodEnd())
                .openingTotalDebit(entity.getOpeningTotalDebit())
                .openingTotalCredit(entity.getOpeningTotalCredit())
                .periodTotalDebit(entity.getPeriodTotalDebit())
                .periodTotalCredit(entity.getPeriodTotalCredit())
                .closingTotalDebit(entity.getClosingTotalDebit())
                .closingTotalCredit(entity.getClosingTotalCredit())
                .journalCount(entity.getJournalCount())
                .entryCount(entity.getEntryCount())
                .activeEscrowBalance(entity.getActiveEscrowBalance())
                .pendingPayableBalance(entity.getPendingPayableBalance())
                .compensatedAmountTotal(entity.getCompensatedAmountTotal())
                .reconciliationRunId(entity.getReconciliationRunId())
                .integrityHash(entity.getIntegrityHash())
                .createdByUserId(entity.getCreatedByUserId())
                .finalizedAt(entity.getFinalizedAt())
                .accountBalances(lineDtos)
                .build();
    }

    private HistoricalBalanceVerificationDto mapToVerificationDto(
            ReferralHistoricalBalanceVerificationEntity entity,
            String periodReference,
            String snapshotReference
    ) {
        return HistoricalBalanceVerificationDto.builder()
                .id(entity.getId())
                .verificationReference(entity.getVerificationReference())
                .financialPeriodId(entity.getFinancialPeriodId())
                .periodReference(periodReference)
                .periodSnapshotId(entity.getPeriodSnapshotId())
                .snapshotReference(snapshotReference)
                .companyId(entity.getCompanyId())
                .currency(entity.getCurrency())
                .outcome(entity.getOutcome())
                .recalculatedOpeningDebit(entity.getRecalculatedOpeningDebit())
                .recalculatedOpeningCredit(entity.getRecalculatedOpeningCredit())
                .recalculatedPeriodDebit(entity.getRecalculatedPeriodDebit())
                .recalculatedPeriodCredit(entity.getRecalculatedPeriodCredit())
                .recalculatedClosingDebit(entity.getRecalculatedClosingDebit())
                .recalculatedClosingCredit(entity.getRecalculatedClosingCredit())
                .recalculatedJournalCount(entity.getRecalculatedJournalCount())
                .recalculatedEntryCount(entity.getRecalculatedEntryCount())
                .recalculatedIntegrityHash(entity.getRecalculatedIntegrityHash())
                .hashMatches(entity.getHashMatches())
                .balancesMatch(entity.getBalancesMatch())
                .accountsVerified(entity.getAccountsVerified())
                .accountsMismatched(entity.getAccountsMismatched())
                .discrepancyDetails(entity.getDiscrepancyDetails())
                .verifiedByUserId(entity.getVerifiedByUserId())
                .verifiedAt(entity.getVerifiedAt())
                .build();
    }
}

