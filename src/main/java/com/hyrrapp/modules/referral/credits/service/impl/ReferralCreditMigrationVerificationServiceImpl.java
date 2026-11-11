package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.dto.ExecuteCreditMigrationRequest;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationExceptionDto;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationRunDto;
import com.hyrrapp.modules.referral.credits.dto.ResolveCreditMigrationExceptionRequest;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditMigrationVerificationService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.hiring.entity.ReferralHiringRewardEligibilityEntity;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import com.hyrrapp.modules.referral.hiring.repository.ReferralHiringRewardEligibilityRepository;
import com.hyrrapp.modules.referral.interviewreward.entity.ReferralInterviewRewardEligibilityEntity;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardEligibilityStatus;
import com.hyrrapp.modules.referral.interviewreward.repository.ReferralInterviewRewardEligibilityRepository;
import com.hyrrapp.modules.referral.ledger.entity.ReferralLedgerJournalEntity;
import com.hyrrapp.modules.referral.ledger.period.entity.ReferralLedgerPeriodSnapshotEntity;
import com.hyrrapp.modules.referral.ledger.period.repository.ReferralLedgerPeriodSnapshotRepository;
import com.hyrrapp.modules.referral.ledger.repository.ReferralLedgerJournalRepository;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralCreditMigrationVerificationServiceImpl implements ReferralCreditMigrationVerificationService {

    public static final String SUPPORTED_MIGRATION_VERSION = "V217_1";

    private final ReferralCreditMigrationRunRepository migrationRunRepository;
    private final ReferralCreditMigrationExceptionRepository migrationExceptionRepository;
    private final ReferralHiringRewardEligibilityRepository hiringEligibilityRepository;
    private final ReferralInterviewRewardEligibilityRepository interviewEligibilityRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final HirrCreditLedgerTransactionRepository creditLedgerTransactionRepository;
    private final ReferralLedgerJournalRepository ledgerJournalRepository;
    private final ReferralLedgerPeriodSnapshotRepository periodSnapshotRepository;
    private final HirrCreditDomainAuditLogRepository domainAuditLogRepository;
    private final ReferralTenantIsolationService tenantIsolationService;

    @Override
    @Transactional
    public ReferralCreditMigrationRunDto executeMigrationAndVerification(
            ExecuteCreditMigrationRequest request,
            Authentication authentication) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (request == null) {
            throw new ReferralValidationException("Migration request is required", Map.of("request", "Cannot be null"));
        }

        MigrationExecutionMode mode = request.getExecutionMode() != null
                ? request.getExecutionMode()
                : MigrationExecutionMode.DRY_RUN;

        // Enforce RBAC and tenant isolation
        Long effectiveCompanyId = enforceAuthorizationAndResolveCompany(authentication, principal, request.getCompanyId(), mode);

        // Validate migration version precondition
        String version = request.getMigrationVersion() != null ? request.getMigrationVersion().trim() : SUPPORTED_MIGRATION_VERSION;
        if (!SUPPORTED_MIGRATION_VERSION.equals(version)) {
            throw new ReferralValidationException(
                    "Unsupported migration version: " + version + ". Expected " + SUPPORTED_MIGRATION_VERSION,
                    Map.of("migrationVersion", version)
            );
        }

        // Validate idempotency key
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralValidationException(
                    "Idempotency key is required for migration and verification execution",
                    Map.of("idempotencyKey", "Must not be blank")
            );
        }
        String normalizedIdempotencyKey = request.getIdempotencyKey().trim();

        // Idempotent replay check for persisted runs
        Optional<ReferralCreditMigrationRunEntity> existingRun = migrationRunRepository.findByIdempotencyKey(normalizedIdempotencyKey);
        if (existingRun.isPresent()) {
            log.info("Returning existing migration run for idempotencyKey={}", normalizedIdempotencyKey);
            List<ReferralCreditMigrationExceptionEntity> savedEx = migrationExceptionRepository
                    .findByMigrationRunIdOrderByCreatedAtAsc(existingRun.get().getId());
            return toRunDto(existingRun.get(), savedEx, Map.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        int batchSize = (request.getBatchSize() != null && request.getBatchSize() >= 1 && request.getBatchSize() <= 500)
                ? request.getBatchSize()
                : 100;

        LocalDateTime startedAt = LocalDateTime.now();
        String runReference = "MIG-RUN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        int recordsExamined = 0;
        int legacyMonetaryPreservedCount = 0;
        int authoritativeCreditVerifiedCount = 0;
        int historicalPromiseFlaggedCount = 0;
        int ambiguousQuarantinedCount = 0;
        int duplicateCandidateCount = 0;
        int recordsUpdatedCount = 0;
        int monetaryJournalsVerifiedCount = 0;
        int closedPeriodSnapshotsVerifiedCount = 0;

        boolean monetaryIntegrityOk = true;
        boolean creditIntegrityOk = true;
        boolean attributionIntegrityOk = true;

        Map<String, BigDecimal> monetaryTotalsByCurrency = new LinkedHashMap<>();
        BigDecimal totalVerifiedPendingCredits = BigDecimal.ZERO;
        BigDecimal totalVerifiedAvailableCredits = BigDecimal.ZERO;
        BigDecimal totalVerifiedReversedCredits = BigDecimal.ZERO;

        List<ReferralCreditMigrationExceptionEntity> detectedExceptions = new ArrayList<>();

        // =========================================================================
        // 1. HISTORICAL MONETARY INTEGRITY & CLOSED PERIOD SNAPSHOT VERIFICATION
        // =========================================================================
        List<ReferralLedgerJournalEntity> journals = effectiveCompanyId != null
                ? ledgerJournalRepository.findByCompanyId(effectiveCompanyId)
                : ledgerJournalRepository.findAll();

        for (ReferralLedgerJournalEntity journal : journals) {
            recordsExamined++;
            monetaryJournalsVerifiedCount++;
            String currency = journal.getCurrency() != null ? journal.getCurrency().toUpperCase() : "USD";
            BigDecimal debit = journal.getTotalDebitAmount() != null ? journal.getTotalDebitAmount() : BigDecimal.ZERO;
            BigDecimal credit = journal.getTotalCreditAmount() != null ? journal.getTotalCreditAmount() : BigDecimal.ZERO;

            if (debit.compareTo(credit) != 0) {
                monetaryIntegrityOk = false;
                detectedExceptions.add(buildException(
                        effectiveCompanyId != null ? effectiveCompanyId : journal.getCompanyId(),
                        HistoricalRecordClassification.HISTORICAL_MONETARY_TRANSACTION,
                        MigrationExceptionCategory.MONETARY_LEDGER_DISCREPANCY,
                        "HIGH",
                        "referral_ledger_journals",
                        journal.getId(),
                        journal.getJournalNumber(),
                        "Monetary journal debit (" + debit + ") does not match credit (" + credit + ")"
                ));
            } else {
                legacyMonetaryPreservedCount++;
                monetaryTotalsByCurrency.merge(currency, debit, BigDecimal::add);
            }
        }

        List<ReferralLedgerPeriodSnapshotEntity> snapshots = periodSnapshotRepository.findAll();
        for (ReferralLedgerPeriodSnapshotEntity snap : snapshots) {
            if (effectiveCompanyId != null && !Objects.equals(snap.getCompanyId(), effectiveCompanyId)) {
                continue;
            }
            recordsExamined++;
            closedPeriodSnapshotsVerifiedCount++;
            BigDecimal closeDebit = snap.getClosingTotalDebit() != null ? snap.getClosingTotalDebit() : BigDecimal.ZERO;
            BigDecimal closeCredit = snap.getClosingTotalCredit() != null ? snap.getClosingTotalCredit() : BigDecimal.ZERO;
            if (closeDebit.compareTo(closeCredit) != 0 || snap.getIntegrityHash() == null || snap.getIntegrityHash().isBlank()) {
                monetaryIntegrityOk = false;
                detectedExceptions.add(buildException(
                        snap.getCompanyId(),
                        HistoricalRecordClassification.HISTORICAL_MONETARY_TRANSACTION,
                        MigrationExceptionCategory.MONETARY_LEDGER_DISCREPANCY,
                        "HIGH",
                        "referral_ledger_period_snapshots",
                        snap.getId(),
                        snap.getSnapshotReference(),
                        "Closed period snapshot imbalance or missing integrity hash"
                ));
            }
        }

        // =========================================================================
        // 2. BOUNDED BATCH CLASSIFICATION OF HIRING & INTERVIEW ELIGIBILITY RECORDS
        // =========================================================================
        int pageNum = 0;
        Page<ReferralHiringRewardEligibilityEntity> hiringPage;
        do {
            hiringPage = effectiveCompanyId != null
                    ? hiringEligibilityRepository.findByCompanyId(effectiveCompanyId, PageRequest.of(pageNum, batchSize))
                    : hiringEligibilityRepository.findAll(PageRequest.of(pageNum, batchSize));

            for (ReferralHiringRewardEligibilityEntity h : hiringPage.getContent()) {
                recordsExamined++;
                boolean hasCreditRef = h.getCreditAwardReference() != null && !h.getCreditAwardReference().isBlank();
                BigDecimal creditQty = h.getCreditRewardQuantity() != null ? h.getCreditRewardQuantity() : BigDecimal.ZERO;
                BigDecimal monetaryAmt = h.getRewardAmount() != null ? h.getRewardAmount() : BigDecimal.ZERO;

                if (hasCreditRef && (creditQty.compareTo(BigDecimal.ZERO) <= 0 || h.getRewardUnitType() == RewardUnitType.LEGACY_MONETARY)) {
                    // Ambiguous record: has credit award reference but non-positive credit quantity or conflicting LEGACY_MONETARY unit
                    ambiguousQuarantinedCount++;
                    creditIntegrityOk = false;
                    detectedExceptions.add(buildException(
                            h.getCompanyId(),
                            HistoricalRecordClassification.AMBIGUOUS_RECORD,
                            MigrationExceptionCategory.AMBIGUOUS_UNIT_OR_AMOUNT,
                            "HIGH",
                            "referral_hiring_reward_eligibilities",
                            h.getId(),
                            h.getCreditAwardReference(),
                            "Hiring reward eligibility #" + h.getId() + " has creditAwardReference=" + h.getCreditAwardReference()
                                    + " with conflicting creditRewardQuantity=" + creditQty + " or unit=" + h.getRewardUnitType()
                    ));
                } else if (!hasCreditRef && creditQty.compareTo(BigDecimal.ZERO) == 0 && monetaryAmt.compareTo(BigDecimal.ZERO) > 0) {
                    // Historical monetary record or promise — NEVER implicitly convert currency to Hirr Credits
                    legacyMonetaryPreservedCount++;
                    if (h.getRewardUnitType() == RewardUnitType.HIRR_CREDITS && mode == MigrationExecutionMode.CONTROLLED_EXECUTION) {
                        h.setRewardUnitType(RewardUnitType.LEGACY_MONETARY);
                        hiringEligibilityRepository.save(h);
                        recordsUpdatedCount++;
                    }
                    if (h.getStatus() == HiringRewardEligibilityStatus.ELIGIBLE || h.getStatus() == HiringRewardEligibilityStatus.REQUIRES_REVIEW) {
                        historicalPromiseFlaggedCount++;
                        detectedExceptions.add(buildException(
                                h.getCompanyId(),
                                HistoricalRecordClassification.HISTORICAL_REWARD_PROMISE,
                                MigrationExceptionCategory.UNAPPROVED_CONVERSION_CANDIDATE,
                                "MEDIUM",
                                "referral_hiring_reward_eligibilities",
                                h.getId(),
                                "HIRE-ELIG-" + h.getId(),
                                "Historical monetary reward promise (" + h.getCurrency() + " " + monetaryAmt
                                        + ") preserved as LEGACY_MONETARY; automatic currency-to-credit conversion is prohibited without an approved conversion policy"
                        ));
                    }
                } else if (hasCreditRef && creditQty.compareTo(BigDecimal.ZERO) > 0) {
                    authoritativeCreditVerifiedCount++;
                }
            }
            pageNum++;
        } while (hiringPage != null && hiringPage.hasNext());

        int interviewPageNum = 0;
        Page<ReferralInterviewRewardEligibilityEntity> interviewPage;
        do {
            interviewPage = effectiveCompanyId != null
                    ? interviewEligibilityRepository.findByCompanyId(effectiveCompanyId, PageRequest.of(interviewPageNum, batchSize))
                    : interviewEligibilityRepository.findAll(PageRequest.of(interviewPageNum, batchSize));

            for (ReferralInterviewRewardEligibilityEntity ire : interviewPage.getContent()) {
                recordsExamined++;
                boolean hasCreditRef = ire.getCreditAwardReference() != null && !ire.getCreditAwardReference().isBlank();
                BigDecimal creditQty = ire.getCreditRewardQuantity() != null ? ire.getCreditRewardQuantity() : BigDecimal.ZERO;
                BigDecimal monetaryAmt = ire.getRewardAmount() != null ? ire.getRewardAmount() : BigDecimal.ZERO;

                if (hasCreditRef && (creditQty.compareTo(BigDecimal.ZERO) <= 0 || ire.getRewardUnitType() == RewardUnitType.LEGACY_MONETARY)) {
                    ambiguousQuarantinedCount++;
                    creditIntegrityOk = false;
                    detectedExceptions.add(buildException(
                            ire.getCompanyId(),
                            HistoricalRecordClassification.AMBIGUOUS_RECORD,
                            MigrationExceptionCategory.AMBIGUOUS_UNIT_OR_AMOUNT,
                            "HIGH",
                            "referral_interview_reward_eligibilities",
                            ire.getId(),
                            ire.getCreditAwardReference(),
                            "Interview reward eligibility #" + ire.getId() + " has creditAwardReference=" + ire.getCreditAwardReference()
                                    + " with conflicting creditRewardQuantity=" + creditQty + " or unit=" + ire.getRewardUnitType()
                    ));
                } else if (!hasCreditRef && creditQty.compareTo(BigDecimal.ZERO) == 0 && monetaryAmt.compareTo(BigDecimal.ZERO) > 0) {
                    legacyMonetaryPreservedCount++;
                    if (ire.getRewardUnitType() == RewardUnitType.HIRR_CREDITS && mode == MigrationExecutionMode.CONTROLLED_EXECUTION) {
                        ire.setRewardUnitType(RewardUnitType.LEGACY_MONETARY);
                        interviewEligibilityRepository.save(ire);
                        recordsUpdatedCount++;
                    }
                    if (ire.getStatus() == InterviewRewardEligibilityStatus.ELIGIBLE || ire.getStatus() == InterviewRewardEligibilityStatus.REQUIRES_REVIEW) {
                        historicalPromiseFlaggedCount++;
                        detectedExceptions.add(buildException(
                                ire.getCompanyId(),
                                HistoricalRecordClassification.HISTORICAL_REWARD_PROMISE,
                                MigrationExceptionCategory.UNAPPROVED_CONVERSION_CANDIDATE,
                                "MEDIUM",
                                "referral_interview_reward_eligibilities",
                                ire.getId(),
                                "INT-ELIG-" + ire.getId(),
                                "Historical interview monetary reward promise (" + ire.getCurrency() + " " + monetaryAmt
                                        + ") preserved as LEGACY_MONETARY; automatic currency-to-credit conversion is prohibited"
                        ));
                    }
                } else if (hasCreditRef && creditQty.compareTo(BigDecimal.ZERO) > 0) {
                    authoritativeCreditVerifiedCount++;
                }
            }
            interviewPageNum++;
        } while (interviewPage != null && interviewPage.hasNext());

        // =========================================================================
        // 3. CREDIT LEDGER, DUPLICATE ISSUANCE, REVERSAL & ATTRIBUTION VERIFICATION
        // =========================================================================
        List<ReferralCreditAwardRecordEntity> awards = effectiveCompanyId != null
                ? creditAwardRepository.findByCompanyIdOrderByCreatedAtDesc(effectiveCompanyId)
                : creditAwardRepository.findAll();

        Set<String> seenSubmissionMilestoneKeys = new HashSet<>();
        Map<Long, BigDecimal> expectedPendingByAccountId = new HashMap<>();
        Map<Long, BigDecimal> expectedAvailableByAccountId = new HashMap<>();
        Map<Long, BigDecimal> expectedReversedByAccountId = new HashMap<>();

        for (ReferralCreditAwardRecordEntity award : awards) {
            recordsExamined++;
            String dedupKey = award.getReferralSubmissionId() + ":" + award.getQualifyingMilestone() + ":" + award.getSourceEligibilityType();
            if (!seenSubmissionMilestoneKeys.add(dedupKey)) {
                duplicateCandidateCount++;
                creditIntegrityOk = false;
                detectedExceptions.add(buildException(
                        award.getCompanyId(),
                        HistoricalRecordClassification.AMBIGUOUS_RECORD,
                        MigrationExceptionCategory.DUPLICATE_REWARD_CANDIDATE,
                        "HIGH",
                        "referral_credit_award_records",
                        award.getId(),
                        award.getCreditAwardReference(),
                        "Duplicate credit award detected for submission/milestone/type key: " + dedupKey
                ));
            }

            // Attribution & fraud clearance check
            if (award.getReferralSubmissionId() == null || award.getCampaignId() == null || award.getReferrerUserId() == null
                    || (Boolean.TRUE.equals(award.getFraudConfirmed())
                    && (award.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE
                    || award.getLifecycleState() == CreditRewardLifecycleState.PENDING))) {
                attributionIntegrityOk = false;
                detectedExceptions.add(buildException(
                        award.getCompanyId(),
                        HistoricalRecordClassification.AMBIGUOUS_RECORD,
                        MigrationExceptionCategory.INVALID_REFERRAL_ATTRIBUTION,
                        "HIGH",
                        "referral_credit_award_records",
                        award.getId(),
                        award.getCreditAwardReference(),
                        "Credit award " + award.getCreditAwardReference() + " failed attribution or fraud clearance verification"
                ));
            }

            // Ledger transaction existence check
            List<HirrCreditLedgerTransactionEntity> awardTxs = creditLedgerTransactionRepository
                    .findByCreditAwardIdOrderByCreatedAtAsc(award.getId());
            if (awardTxs == null || awardTxs.isEmpty()) {
                ambiguousQuarantinedCount++;
                creditIntegrityOk = false;
                detectedExceptions.add(buildException(
                        award.getCompanyId(),
                        HistoricalRecordClassification.AMBIGUOUS_RECORD,
                        MigrationExceptionCategory.MISSING_CREDIT_LEDGER_ENTRY,
                        "HIGH",
                        "referral_credit_award_records",
                        award.getId(),
                        award.getCreditAwardReference(),
                        "Credit award " + award.getCreditAwardReference() + " has no corresponding immutable credit ledger transaction"
                ));
            } else {
                authoritativeCreditVerifiedCount++;
            }

            // Reversal integrity check
            if (award.getLifecycleState() == CreditRewardLifecycleState.REVERSED
                    || award.getLifecycleState() == CreditRewardLifecycleState.CANCELLED) {
                BigDecimal revQty = award.getReversedCreditQuantity() != null ? award.getReversedCreditQuantity() : BigDecimal.ZERO;
                boolean hasReversalTx = awardTxs != null && awardTxs.stream().anyMatch(tx ->
                        tx.getTransactionType() == HirrCreditTransactionType.REWARD_REVERSAL
                                || tx.getTransactionType() == HirrCreditTransactionType.CORRECTION_TRANSACTION
                                || tx.getTransactionType() == HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT);
                if (revQty.compareTo(BigDecimal.ZERO) <= 0 || !hasReversalTx) {
                    creditIntegrityOk = false;
                    detectedExceptions.add(buildException(
                            award.getCompanyId(),
                            HistoricalRecordClassification.AMBIGUOUS_RECORD,
                            MigrationExceptionCategory.INCONSISTENT_CREDIT_REVERSAL,
                            "HIGH",
                            "referral_credit_award_records",
                            award.getId(),
                            award.getCreditAwardReference(),
                            "Reversed/cancelled credit award " + award.getCreditAwardReference() + " lacks reversal ledger transaction or positive reversed quantity"
                    ));
                }
            }

            // Accumulate expected balances per account position
            Long posId = award.getAccountPositionId();
            if (posId != null) {
                if (award.getLifecycleState() == CreditRewardLifecycleState.PENDING
                        || award.getLifecycleState() == CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW) {
                    expectedPendingByAccountId.merge(posId, award.getCreditQuantity(), BigDecimal::add);
                } else if (award.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE) {
                    expectedAvailableByAccountId.merge(posId, award.getAvailableCreditQuantity(), BigDecimal::add);
                }
                if (award.getReversedCreditQuantity() != null && award.getReversedCreditQuantity().compareTo(BigDecimal.ZERO) > 0) {
                    expectedReversedByAccountId.merge(posId, award.getReversedCreditQuantity(), BigDecimal::add);
                }
            }
        }

        // Verify account positions against expected award/ledger balances
        Set<Long> positionIdsToVerify = new LinkedHashSet<>();
        positionIdsToVerify.addAll(expectedPendingByAccountId.keySet());
        positionIdsToVerify.addAll(expectedAvailableByAccountId.keySet());
        positionIdsToVerify.addAll(expectedReversedByAccountId.keySet());

        for (Long posId : positionIdsToVerify) {
            Optional<HirrCreditAccountPositionEntity> posOpt = accountPositionRepository.findById(posId);
            if (posOpt.isEmpty()) {
                creditIntegrityOk = false;
                continue;
            }
            HirrCreditAccountPositionEntity pos = posOpt.get();
            recordsExamined++;

            BigDecimal expPending = expectedPendingByAccountId.getOrDefault(posId, BigDecimal.ZERO);
            BigDecimal expReversed = expectedReversedByAccountId.getOrDefault(posId, BigDecimal.ZERO);

            if (pos.getPendingCredits().compareTo(expPending) != 0
                    || pos.getReversedCredits().compareTo(expReversed) != 0
                    || (!Boolean.TRUE.equals(pos.getAllowNegativeBalance()) && pos.getAvailableCredits().compareTo(BigDecimal.ZERO) < 0)) {
                creditIntegrityOk = false;
                detectedExceptions.add(buildException(
                        pos.getCompanyId() != null ? pos.getCompanyId() : effectiveCompanyId,
                        HistoricalRecordClassification.AMBIGUOUS_RECORD,
                        MigrationExceptionCategory.CREDIT_BALANCE_MISMATCH,
                        "HIGH",
                        "hirr_credit_account_positions",
                        pos.getId(),
                        pos.getAccountReference(),
                        "Credit account position " + pos.getAccountReference()
                                + " balance mismatch: pending=" + pos.getPendingCredits() + " (expected " + expPending
                                + "), reversed=" + pos.getReversedCredits() + " (expected " + expReversed + ")"
                ));
            } else {
                totalVerifiedPendingCredits = totalVerifiedPendingCredits.add(pos.getPendingCredits());
                totalVerifiedAvailableCredits = totalVerifiedAvailableCredits.add(pos.getAvailableCredits());
                totalVerifiedReversedCredits = totalVerifiedReversedCredits.add(pos.getReversedCredits());
            }
        }

        MigrationRunStatus finalStatus = detectedExceptions.isEmpty()
                ? MigrationRunStatus.COMPLETED
                : MigrationRunStatus.COMPLETED_WITH_EXCEPTIONS;

        ReferralCreditMigrationRunEntity runEntity = ReferralCreditMigrationRunEntity.builder()
                .runReference(runReference)
                .migrationVersion(version)
                .executionMode(mode)
                .companyId(effectiveCompanyId)
                .status(finalStatus)
                .batchSize(batchSize)
                .recordsExamined(recordsExamined)
                .legacyMonetaryPreservedCount(legacyMonetaryPreservedCount)
                .authoritativeCreditVerifiedCount(authoritativeCreditVerifiedCount)
                .historicalPromiseFlaggedCount(historicalPromiseFlaggedCount)
                .ambiguousQuarantinedCount(ambiguousQuarantinedCount)
                .duplicateCandidateCount(duplicateCandidateCount)
                .recordsUpdatedCount(recordsUpdatedCount)
                .exceptionsDetectedCount(detectedExceptions.size())
                .monetaryJournalsVerifiedCount(monetaryJournalsVerifiedCount)
                .closedPeriodSnapshotsVerifiedCount(closedPeriodSnapshotsVerifiedCount)
                .monetaryIntegrityVerified(monetaryIntegrityOk)
                .creditIntegrityVerified(creditIntegrityOk)
                .attributionIntegrityVerified(attributionIntegrityOk)
                .idempotencyKey(normalizedIdempotencyKey)
                .initiatedByUserId(principal.getId())
                .initiatedByRole(principal.getRole() != null ? principal.getRole().name() : "UNKNOWN")
                .startedAt(startedAt)
                .completedAt(LocalDateTime.now())
                .build();

        // DRY_RUN is strictly non-mutating: do not persist run or exception records during DRY_RUN
        if (mode != MigrationExecutionMode.DRY_RUN) {
            runEntity = migrationRunRepository.save(runEntity);
            Long savedRunId = runEntity.getId();
            for (ReferralCreditMigrationExceptionEntity ex : detectedExceptions) {
                ex.setMigrationRunId(savedRunId);
                migrationExceptionRepository.save(ex);
            }
            recordDomainAudit(
                    effectiveCompanyId,
                    principal,
                    "CREDIT_MIGRATION_" + mode.name(),
                    runEntity.getId(),
                    "Executed Module 59 " + mode.name() + " run " + runReference + " (examined=" + recordsExamined
                            + ", updated=" + recordsUpdatedCount + ", exceptions=" + detectedExceptions.size() + ")"
            );
        }

        return toRunDto(
                runEntity,
                detectedExceptions,
                monetaryTotalsByCurrency,
                totalVerifiedPendingCredits,
                totalVerifiedAvailableCredits,
                totalVerifiedReversedCredits
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralCreditMigrationRunDto getMigrationRun(
            String runReference,
            Authentication authentication) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        ReferralCreditMigrationRunEntity run = migrationRunRepository.findByRunReference(runReference)
                .orElseThrow(() -> new ReferralNotFoundException("Migration run not found: " + runReference));

        enforceReadAccess(authentication, principal, run.getCompanyId());
        List<ReferralCreditMigrationExceptionEntity> exceptions = migrationExceptionRepository
                .findByMigrationRunIdOrderByCreatedAtAsc(run.getId());

        return toRunDto(run, exceptions, Map.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralCreditMigrationRunDto> listMigrationRuns(
            Long companyId,
            Authentication authentication) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = enforceReadAccess(authentication, principal, companyId);

        List<ReferralCreditMigrationRunEntity> runs = effectiveCompanyId != null
                ? migrationRunRepository.findByCompanyIdOrderByCreatedAtDesc(effectiveCompanyId)
                : migrationRunRepository.findAllByOrderByCreatedAtDesc();

        return runs.stream()
                .map(r -> toRunDto(r, List.of(), Map.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralCreditMigrationExceptionDto> listMigrationExceptions(
            Long companyId,
            MigrationExceptionResolutionStatus statusFilter,
            Authentication authentication) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = enforceReadAccess(authentication, principal, companyId);

        List<ReferralCreditMigrationExceptionEntity> exceptions;
        if (effectiveCompanyId != null && statusFilter != null) {
            exceptions = migrationExceptionRepository.findByCompanyIdAndResolutionStatusOrderByCreatedAtDesc(effectiveCompanyId, statusFilter);
        } else if (effectiveCompanyId != null) {
            exceptions = migrationExceptionRepository.findByCompanyIdOrderByCreatedAtDesc(effectiveCompanyId);
        } else if (statusFilter != null) {
            exceptions = migrationExceptionRepository.findByResolutionStatusOrderByCreatedAtDesc(statusFilter);
        } else {
            exceptions = migrationExceptionRepository.findAll();
        }

        return exceptions.stream().map(this::toExceptionDto).toList();
    }

    @Override
    @Transactional
    public ReferralCreditMigrationExceptionDto resolveMigrationException(
            String exceptionReference,
            ResolveCreditMigrationExceptionRequest request,
            Authentication authentication) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() != Role.SUPER_ADMIN && principal.getRole() != Role.ADMIN) {
            throw new ReferralAccessDeniedException(
                    "REF-MIG-AUTH-002",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Only SUPER_ADMIN or ADMIN can resolve credit migration exceptions"
            );
        }

        if (request == null || request.getResolutionStatus() == null
                || request.getResolutionNotes() == null || request.getResolutionNotes().isBlank()) {
            throw new ReferralValidationException(
                    "Resolution status and notes are required",
                    Map.of("resolutionNotes", "Must not be blank")
            );
        }

        ReferralCreditMigrationExceptionEntity entity = migrationExceptionRepository
                .findByExceptionReference(exceptionReference)
                .orElseThrow(() -> new ReferralNotFoundException("Migration exception not found: " + exceptionReference));

        entity.setResolutionStatus(request.getResolutionStatus());
        entity.setResolutionNotes(request.getResolutionNotes().trim());
        entity.setResolvedByUserId(principal.getId());
        entity.setResolvedAt(LocalDateTime.now());

        ReferralCreditMigrationExceptionEntity saved = migrationExceptionRepository.save(entity);

        recordDomainAudit(
                saved.getCompanyId(),
                principal,
                "RESOLVE_MIGRATION_EXCEPTION",
                saved.getId(),
                "Resolved migration exception " + exceptionReference + " as " + saved.getResolutionStatus()
                        + ": " + saved.getResolutionNotes()
        );

        return toExceptionDto(saved);
    }

    // --- Helper Methods ---

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authentication required");
        }
        return principal;
    }

    private Long enforceAuthorizationAndResolveCompany(
            Authentication authentication,
            UserPrincipal principal,
            Long requestedCompanyId,
            MigrationExecutionMode mode) {

        Role role = principal.getRole();
        boolean isPlatformAdmin = (role == Role.SUPER_ADMIN || role == Role.ADMIN);

        if (isPlatformAdmin) {
            return requestedCompanyId;
        }

        if (role == Role.COMPANY_OWNER) {
            if (mode == MigrationExecutionMode.CONTROLLED_EXECUTION) {
                throw new ReferralAccessDeniedException(
                        "REF-MIG-AUTH-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Controlled historical migration execution requires SUPER_ADMIN or ADMIN authority"
                );
            }
            Long effectiveCompanyId = requestedCompanyId != null ? requestedCompanyId : TenantContextHolder.getTenantId();
            if (effectiveCompanyId == null) {
                throw new ReferralAccessDeniedException(
                        "REF-MIG-TENANT-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Company tenant context is required for company-scoped migration verification"
                );
            }
            tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            return effectiveCompanyId;
        }

        throw new ReferralAccessDeniedException(
                "REF-MIG-AUTH-003",
                ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                "Role " + role + " is not authorized to invoke referral credit migration or reconciliation operations"
        );
    }

    private Long enforceReadAccess(Authentication authentication, UserPrincipal principal, Long requestedCompanyId) {
        Role role = principal.getRole();
        if (role == Role.SUPER_ADMIN || role == Role.ADMIN) {
            return requestedCompanyId;
        }
        if (role == Role.COMPANY_OWNER) {
            Long effectiveCompanyId = requestedCompanyId != null ? requestedCompanyId : TenantContextHolder.getTenantId();
            if (effectiveCompanyId == null) {
                throw new ReferralAccessDeniedException(
                        "REF-MIG-TENANT-002",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "Company tenant context is required"
                );
            }
            tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            return effectiveCompanyId;
        }
        throw new ReferralAccessDeniedException(
                "REF-MIG-AUTH-004",
                ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                "Unauthorized access to migration reconciliation data"
        );
    }

    private ReferralCreditMigrationExceptionEntity buildException(
            Long companyId,
            HistoricalRecordClassification classification,
            MigrationExceptionCategory category,
            String severity,
            String sourceTable,
            Long sourceRecordId,
            String sourceReference,
            String diagnosticSummary) {

        return ReferralCreditMigrationExceptionEntity.builder()
                .exceptionReference("MIG-EXC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .companyId(companyId)
                .recordClassification(classification)
                .exceptionCategory(category)
                .severity(severity)
                .sourceTable(sourceTable)
                .sourceRecordId(sourceRecordId)
                .sourceReference(sourceReference)
                .diagnosticSummary(diagnosticSummary)
                .resolutionStatus(MigrationExceptionResolutionStatus.OPEN)
                .createdAt(LocalDateTime.now())
                .build();
    }

    private void recordDomainAudit(
            Long companyId,
            UserPrincipal principal,
            String action,
            Long entityId,
            String reason) {

        HirrCreditDomainAuditLogEntity audit = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("CRD-AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType("REFERRAL_CREDIT_MIGRATION")
                .entityId(entityId)
                .companyId(companyId)
                .actorUserId(principal.getId())
                .actorRole(principal.getRole() != null ? principal.getRole().name() : "UNKNOWN")
                .action(action)
                .reason(reason)
                .createdAt(LocalDateTime.now())
                .build();
        domainAuditLogRepository.save(audit);
    }

    private ReferralCreditMigrationRunDto toRunDto(
            ReferralCreditMigrationRunEntity entity,
            List<ReferralCreditMigrationExceptionEntity> exceptions,
            Map<String, BigDecimal> monetaryTotalsByCurrency,
            BigDecimal totalVerifiedPendingCredits,
            BigDecimal totalVerifiedAvailableCredits,
            BigDecimal totalVerifiedReversedCredits) {

        return ReferralCreditMigrationRunDto.builder()
                .id(entity.getId())
                .runReference(entity.getRunReference())
                .migrationVersion(entity.getMigrationVersion())
                .executionMode(entity.getExecutionMode())
                .companyId(entity.getCompanyId())
                .status(entity.getStatus())
                .batchSize(entity.getBatchSize())
                .recordsExamined(entity.getRecordsExamined())
                .legacyMonetaryPreservedCount(entity.getLegacyMonetaryPreservedCount())
                .authoritativeCreditVerifiedCount(entity.getAuthoritativeCreditVerifiedCount())
                .historicalPromiseFlaggedCount(entity.getHistoricalPromiseFlaggedCount())
                .ambiguousQuarantinedCount(entity.getAmbiguousQuarantinedCount())
                .duplicateCandidateCount(entity.getDuplicateCandidateCount())
                .recordsUpdatedCount(entity.getRecordsUpdatedCount())
                .exceptionsDetectedCount(entity.getExceptionsDetectedCount())
                .monetaryJournalsVerifiedCount(entity.getMonetaryJournalsVerifiedCount())
                .closedPeriodSnapshotsVerifiedCount(entity.getClosedPeriodSnapshotsVerifiedCount())
                .monetaryIntegrityVerified(entity.getMonetaryIntegrityVerified())
                .creditIntegrityVerified(entity.getCreditIntegrityVerified())
                .attributionIntegrityVerified(entity.getAttributionIntegrityVerified())
                .idempotencyKey(entity.getIdempotencyKey())
                .initiatedByUserId(entity.getInitiatedByUserId())
                .initiatedByRole(entity.getInitiatedByRole())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .monetaryTotalsByCurrency(monetaryTotalsByCurrency != null ? monetaryTotalsByCurrency : Map.of())
                .totalVerifiedPendingCredits(totalVerifiedPendingCredits != null ? totalVerifiedPendingCredits : BigDecimal.ZERO)
                .totalVerifiedAvailableCredits(totalVerifiedAvailableCredits != null ? totalVerifiedAvailableCredits : BigDecimal.ZERO)
                .totalVerifiedReversedCredits(totalVerifiedReversedCredits != null ? totalVerifiedReversedCredits : BigDecimal.ZERO)
                .exceptions(exceptions != null ? exceptions.stream().map(this::toExceptionDto).toList() : List.of())
                .build();
    }

    private ReferralCreditMigrationExceptionDto toExceptionDto(ReferralCreditMigrationExceptionEntity entity) {
        return ReferralCreditMigrationExceptionDto.builder()
                .id(entity.getId())
                .exceptionReference(entity.getExceptionReference())
                .migrationRunId(entity.getMigrationRunId())
                .companyId(entity.getCompanyId())
                .recordClassification(entity.getRecordClassification())
                .exceptionCategory(entity.getExceptionCategory())
                .severity(entity.getSeverity())
                .sourceTable(entity.getSourceTable())
                .sourceRecordId(entity.getSourceRecordId())
                .sourceReference(entity.getSourceReference())
                .diagnosticSummary(entity.getDiagnosticSummary())
                .resolutionStatus(entity.getResolutionStatus())
                .resolvedByUserId(entity.getResolvedByUserId())
                .resolutionNotes(entity.getResolutionNotes())
                .resolvedAt(entity.getResolvedAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

