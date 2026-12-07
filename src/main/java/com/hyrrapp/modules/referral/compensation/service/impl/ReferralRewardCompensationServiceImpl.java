package com.hyrrapp.modules.referral.compensation.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.repository.CampaignBountyReservationRepository;
import com.hyrrapp.modules.referral.budget.repository.CampaignReferralBudgetRepository;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialLockCoordinator;
import com.hyrrapp.modules.referral.compensation.dto.*;
import com.hyrrapp.modules.referral.compensation.entity.ReferralRewardCompensationRecordEntity;
import com.hyrrapp.modules.referral.compensation.enums.CompensationImpactDecisionOutcome;
import com.hyrrapp.modules.referral.compensation.enums.CompensationTriggerType;
import com.hyrrapp.modules.referral.compensation.enums.TerminationCompensationStatus;
import com.hyrrapp.modules.referral.compensation.repository.ReferralRewardCompensationRecordRepository;
import com.hyrrapp.modules.referral.compensation.service.ReferralRewardCompensationService;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralEscrowAuditLogEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.repository.ReferralEscrowAuditLogRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralPendingPayableRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralRewardEscrowAllocationRepository;
import com.hyrrapp.modules.referral.ledger.dto.CompensateJournalRequest;
import com.hyrrapp.modules.referral.ledger.dto.JournalDto;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerService;
import com.hyrrapp.modules.referral.maturation.entity.ReferralRewardRetentionPolicyEntity;
import com.hyrrapp.modules.referral.maturation.enums.RetentionPolicyStatus;
import com.hyrrapp.modules.referral.maturation.repository.ReferralRewardRetentionPolicyRepository;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.outcome.entity.ReferralEarlyTerminationEntity;
import com.hyrrapp.modules.referral.outcome.model.OutcomeVerificationStatus;
import com.hyrrapp.modules.referral.outcome.repository.ReferralEarlyTerminationRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReferralRewardCompensationServiceImpl implements ReferralRewardCompensationService {

    private final ReferralRewardCompensationRecordRepository compensationRecordRepository;
    private final ReferralPendingPayableRepository payableRepository;
    private final ReferralRewardEscrowAllocationRepository allocationRepository;
    private final ReferralEarlyTerminationRepository earlyTerminationRepository;
    private final ReferralRewardRetentionPolicyRepository retentionPolicyRepository;
    private final ReferralSubmissionRepository submissionRepository;
    private final CampaignReferralBudgetRepository campaignBudgetRepository;
    private final CampaignBountyReservationRepository reservationRepository;
    private final ReferralLedgerService ledgerService;
    private final ReferralEscrowAuditLogRepository auditLogRepository;
    private final ReferralFinancialLockCoordinator lockCoordinator;
    private final ReferralConcurrencyConflictRegistry conflictRegistry;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIntegrationService creditAwardIntegrationService;

    @Override
    @Transactional(readOnly = true)
    public CompensationDecisionResultDto evaluateFinancialImpact(
            Long companyId,
            EvaluateCompensationImpactRequest request,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication, false);

        ReferralEarlyTerminationEntity termination = resolveTermination(request.getEarlyTerminationId(), request.getReferralSubmissionId(), companyId);
        ReferralPendingPayableEntity payable = resolvePayable(request.getPayableId(), request.getReferralSubmissionId(), termination, companyId);
        ReferralRewardEscrowAllocationEntity allocation = resolveAllocation(payable);

        ReferralRewardRetentionPolicyEntity policy = resolveRetentionPolicy(companyId, payable.getCampaignId());

        return assessFinancialImpact(termination, payable, allocation, policy, companyId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public CompensationDecisionResultDto processEarlyTerminationCompensation(
            Long companyId,
            ProcessEarlyTerminationCompensationRequest request,
            Authentication authentication
    ) {
        User actor = validateCompanyAccess(companyId, authentication, true);
        Long actorUserId = actor != null ? actor.getId() : null;

        String idempotencyKey = request.getIdempotencyKey();
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<ReferralRewardCompensationRecordEntity> existing = compensationRecordRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                if (!companyId.equals(existing.get().getCompanyId())) {
                    throw new AccessDeniedException("Compensation idempotency key belongs to another company");
                }
                if ((request.getEarlyTerminationId() != null
                        && !request.getEarlyTerminationId().equals(existing.get().getEarlyTerminationId()))
                        || (request.getReferralSubmissionId() != null
                        && !request.getReferralSubmissionId().equals(existing.get().getReferralSubmissionId()))
                        || (request.getPayableId() != null
                        && !request.getPayableId().equals(existing.get().getPayableId()))) {
                    throw new BadRequestException("Compensation idempotency key was used for a different operation");
                }
                if (conflictRegistry != null) {
                    conflictRegistry.recordIdempotencyReplay("COMPENSATION", idempotencyKey);
                }
                log.info("Idempotent replay detected for compensation key: {}", idempotencyKey);
                return toDecisionResultDto(existing.get());
            }
        }

        ReferralEarlyTerminationEntity termination = resolveTermination(request.getEarlyTerminationId(), request.getReferralSubmissionId(), companyId);
        ReferralPendingPayableEntity payable = resolvePayable(request.getPayableId(), request.getReferralSubmissionId(), termination, companyId);

        // Check if this termination + payable pair has already been processed
        if (termination != null && termination.getId() != null) {
            Optional<ReferralRewardCompensationRecordEntity> existingRecord =
                    compensationRecordRepository.findByEarlyTerminationIdAndPayableId(termination.getId(), payable.getId());
            if (existingRecord.isPresent()) {
                if (!companyId.equals(existingRecord.get().getCompanyId())) {
                    throw new AccessDeniedException("Compensation record belongs to another company");
                }
                if (conflictRegistry != null) {
                    conflictRegistry.recordIdempotencyReplay("COMPENSATION_TERMINATION", termination.getId().toString());
                }
                return toDecisionResultDto(existingRecord.get());
            }
        }

        ReferralRewardEscrowAllocationEntity allocation = resolveAllocation(payable);
        ReferralRewardRetentionPolicyEntity policy = resolveRetentionPolicy(companyId, payable.getCampaignId());

        // 1. Pre-validation of early termination verification status
        if (termination != null && termination.getVerificationStatus() != OutcomeVerificationStatus.VERIFIED) {
            log.warn("Early termination event [{}] is unverified: status [{}]", termination.getId(), termination.getVerificationStatus());
            ReferralRewardCompensationRecordEntity heldRecord = createHeldRecord(
                    companyId, payable, allocation, termination, policy, request,
                    CompensationImpactDecisionOutcome.HELD_FOR_MANUAL_REVIEW,
                    TerminationCompensationStatus.REQUIRES_REVIEW,
                    "Early termination event is unverified with status: " + termination.getVerificationStatus() + ". Placed in review workflow.",
                    actorUserId
            );
            return toDecisionResultDto(heldRecord);
        }

        // 2. Pre-validation of retention period compliance
        int requiredDays = (policy != null && policy.getRetentionDays() != null) ? policy.getRetentionDays() : 90;
        if (termination != null) {
            if (Boolean.TRUE.equals(termination.getRetentionPeriodMet())
                    || (termination.getDaysEmployed() != null && termination.getDaysEmployed() >= requiredDays)) {
                log.info("Candidate met retention period ({} / {} days). No compensation required.",
                        termination.getDaysEmployed(), requiredDays);
                ReferralRewardCompensationRecordEntity noActionRecord = createHeldRecord(
                        companyId, payable, allocation, termination, policy, request,
                        CompensationImpactDecisionOutcome.NO_FINANCIAL_ACTION_REQUIRED,
                        TerminationCompensationStatus.NO_ACTION,
                        "Candidate met the required retention duration (" + termination.getDaysEmployed() + " >= " + requiredDays + " days) prior to termination.",
                        actorUserId
                );
                return toDecisionResultDto(noActionRecord);
            }
        }

        // 3. Check if policy disables early termination disqualification
        if (policy != null && Boolean.FALSE.equals(policy.getDisqualifyOnEarlyTermination())) {
            ReferralRewardCompensationRecordEntity noActionRecord = createHeldRecord(
                    companyId, payable, allocation, termination, policy, request,
                    CompensationImpactDecisionOutcome.NO_FINANCIAL_ACTION_REQUIRED,
                    TerminationCompensationStatus.NO_ACTION,
                    "Applicable retention policy explicitly does not disqualify rewards on early termination.",
                    actorUserId
            );
            return toDecisionResultDto(noActionRecord);
        }

        // 4. Deterministic Locking (Module 49 hierarchy)
        if (lockCoordinator != null) {
            lockCoordinator.lockFundingAndBudget(companyId, payable.getCampaignId(), payable.getCurrency());
        }

        ReferralRewardEscrowAllocationEntity lockedAllocation = allocationRepository.findWithLockById(allocation.getId())
                .orElse(allocation);
        ReferralPendingPayableEntity lockedPayable = payableRepository.findWithLockById(payable.getId())
                .orElse(payable);

        // 5. Check if already paid out
        if (lockedPayable.getStatus() == PendingPayableStatus.PAID) {
            log.warn("Reward payable [{}] is already PAID. Automatic clawback from beneficiary prohibited.", lockedPayable.getId());
            ReferralRewardCompensationRecordEntity reviewRecord = createHeldRecord(
                    companyId, lockedPayable, lockedAllocation, termination, policy, request,
                    CompensationImpactDecisionOutcome.RECOVERY_REQUIRED_POST_PAYOUT,
                    TerminationCompensationStatus.REQUIRES_REVIEW,
                    "Reward already disbursed to beneficiary. Manual dispute and recovery workflow required.",
                    actorUserId
            );
            return toDecisionResultDto(reviewRecord);
        }

        // 6. Check if already forfeited or cancelled
        if (lockedPayable.getStatus() == PendingPayableStatus.FORFEITED || lockedPayable.getStatus() == PendingPayableStatus.CANCELLED) {
            log.info("Payable [{}] already terminal: {}", lockedPayable.getId(), lockedPayable.getStatus());
            Optional<ReferralRewardCompensationRecordEntity> existing = compensationRecordRepository.findByPayableId(lockedPayable.getId());
            if (existing.isPresent()) {
                return toDecisionResultDto(existing.get());
            }
        }

        // 7. Execute State Transitions
        lockedPayable.setStatus(PendingPayableStatus.FORFEITED);
        payableRepository.save(lockedPayable);

        lockedAllocation.setStatus(EscrowAllocationStatus.FORFEITED);
        allocationRepository.save(lockedAllocation);

        // Invalidate referral submission state
        submissionRepository.findById(lockedPayable.getReferralSubmissionId()).ifPresent(sub -> {
            sub.setLifecycleStatus(ReferralLifecycleState.DISQUALIFIED);
            submissionRepository.save(sub);
        });

        // 8. Immutable Compensating Double-Entry Ledger Journal (Module 48 integration)
        Long originalJournalId = lockedAllocation.getLedgerJournalId();
        String originalJournalNumber = lockedAllocation.getLedgerJournalNumber();
        Long compensatingJournalId = null;
        String compensatingJournalNumber = null;

        if (ledgerService != null && originalJournalId != null) {
            try {
                String compensationReason = request.getReason() != null && !request.getReason().isBlank()
                        ? request.getReason()
                        : "Compensating reversal for candidate early employment termination";

                CompensateJournalRequest compReq = CompensateJournalRequest.builder()
                        .reason(compensationReason)
                        .build();

                JournalDto compJournal = ledgerService.compensateJournal(companyId, originalJournalId, compReq, actorUserId);
                if (compJournal != null) {
                    compensatingJournalId = compJournal.getId();
                    compensatingJournalNumber = compJournal.getJournalNumber();
                    log.info("Posted compensating ledger journal [{}] for original journal [{}]",
                            compensatingJournalNumber, originalJournalNumber);
                }
            } catch (Exception ex) {
                log.error("Failed to post compensating journal for original journal [{}]: {}", originalJournalId, ex.getMessage(), ex);
                throw new BadRequestException("Failed to post compensating ledger journal: " + ex.getMessage());
            }
        }

        // 9. Campaign Budget & Reservation Restoration
        boolean budgetRestored = false;
        BigDecimal restoredAmount = BigDecimal.ZERO;
        BigDecimal grossAmount = lockedAllocation.getGrossAmount();

        Optional<CampaignReferralBudgetEntity> budgetOpt =
                campaignBudgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, lockedPayable.getCampaignId());

        if (budgetOpt.isPresent()) {
            CampaignReferralBudgetEntity budget = budgetOpt.get();
            if (budget.getConsumedAmount() != null && budget.getConsumedAmount().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal deduction = budget.getConsumedAmount().min(grossAmount);
                budget.setConsumedAmount(budget.getConsumedAmount().subtract(deduction));
                budget.recalculateAvailableBudget();
                campaignBudgetRepository.save(budget);
                budgetRestored = true;
                restoredAmount = deduction;
                log.info("Restored campaign budget [{}] by [{}] for campaign [{}]",
                        budget.getBudgetCode(), restoredAmount, lockedPayable.getCampaignId());
            }
        }

        // Release/Cancel reservation if present
        if (lockedAllocation.getReservationId() != null) {
            reservationRepository.findById(lockedAllocation.getReservationId()).ifPresent(res -> {
                if (res.getStatus() != BountyReservationStatus.RELEASED && res.getStatus() != BountyReservationStatus.CANCELLED) {
                    res.setStatus(BountyReservationStatus.CANCELLED);
                    reservationRepository.save(res);
                }
            });
        }

        // 10. Persist Immutable Compensation Record
        String compensationRef = "COMP-REC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        String finalIdempotencyKey = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey
                : "COMP-IDEM-" + lockedPayable.getId() + "-" + System.currentTimeMillis();

        ReferralRewardCompensationRecordEntity record = ReferralRewardCompensationRecordEntity.builder()
                .compensationReference(compensationRef)
                .companyId(companyId)
                .campaignId(lockedPayable.getCampaignId())
                .referralSubmissionId(lockedPayable.getReferralSubmissionId())
                .beneficiaryUserId(lockedPayable.getBeneficiaryUserId())
                .earlyTerminationId(termination != null ? termination.getId() : null)
                .allocationId(lockedAllocation.getId())
                .payableId(lockedPayable.getId())
                .retentionPolicyId(policy != null ? policy.getId() : null)
                .originalJournalId(originalJournalId)
                .originalJournalNumber(originalJournalNumber)
                .compensatingJournalId(compensatingJournalId)
                .compensatingJournalNumber(compensatingJournalNumber)
                .triggerType(request.getTriggerType() != null ? request.getTriggerType() : CompensationTriggerType.EARLY_TERMINATION)
                .decisionOutcome(CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED)
                .status(TerminationCompensationStatus.PROCESSED)
                .grossAmount(grossAmount)
                .netPayableAmount(lockedAllocation.getNetPayableAmount())
                .taxWithheldAmount(lockedAllocation.getWithholdingTaxAmount())
                .platformCommissionAmount(lockedAllocation.getPlatformFeeAmount())
                .currency(lockedAllocation.getCurrency())
                .budgetRestored(budgetRestored)
                .restoredBudgetAmount(restoredAmount)
                .decisionExplanation("Verified early candidate termination before retention period. Reward forfeited, compensating ledger journal posted, campaign budget restored.")
                .notes(request.getReason())
                .processedByUserId(actorUserId)
                .idempotencyKey(finalIdempotencyKey)
                .correlationId(request.getCorrelationId())
                .processedAt(LocalDateTime.now())
                .build();

        record = compensationRecordRepository.save(record);

        // 11. Escrow Audit Log
        if (auditLogRepository != null) {
            ReferralEscrowAuditLogEntity audit = ReferralEscrowAuditLogEntity.builder()
                    .allocationId(lockedAllocation.getId())
                    .payableId(lockedPayable.getId())
                    .companyId(companyId)
                    .action("REWARD_EARLY_TERMINATION_COMPENSATED")
                    .previousStatus(EscrowAllocationStatus.ALLOCATED.name())
                    .newStatus(EscrowAllocationStatus.FORFEITED.name())
                    .actorId(actorUserId)
                    .actorType(actor != null ? "USER" : "SYSTEM")
                    .reason("Candidate early termination: compensating journal posted and budget restored")
                    .idempotencyKey(finalIdempotencyKey)
                    .correlationId(request.getCorrelationId())
                    .build();
            auditLogRepository.save(audit);
        }

        return toDecisionResultDto(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public BatchCompensationExecutionSummaryDto processBatchVerifiedEarlyTerminations(int limit, Authentication authentication) {
        User batchActor = requireActiveUser(authentication);
        if (!isPlatformAdmin(batchActor)) {
            throw new AccessDeniedException("Platform administrator authority is required for batch compensation");
        }
        String batchExecutionId = "BATCH-COMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        LocalDateTime startedAt = LocalDateTime.now();
        int safeLimit = Math.clamp(limit, 1, 100);

        Page<ReferralEarlyTerminationEntity> verifiedTerminations = earlyTerminationRepository.findByVerificationStatus(
                OutcomeVerificationStatus.VERIFIED, PageRequest.of(0, safeLimit)
        );

        int totalDiscovered = (int) verifiedTerminations.getTotalElements();
        int totalEvaluated = 0;
        int totalCompensated = 0;
        int totalHeldForReview = 0;
        int totalNoAction = 0;
        int totalFailed = 0;

        for (ReferralEarlyTerminationEntity term : verifiedTerminations.getContent()) {
            totalEvaluated++;
            try {
                ProcessEarlyTerminationCompensationRequest req = ProcessEarlyTerminationCompensationRequest.builder()
                        .earlyTerminationId(term.getId())
                        .referralSubmissionId(term.getReferralSubmissionId())
                        .triggerType(CompensationTriggerType.EARLY_TERMINATION)
                        .reason("Batch processed verified early termination #" + term.getId())
                        .idempotencyKey("BATCH-TERM-" + term.getId())
                        .correlationId(batchExecutionId)
                        .build();

                CompensationDecisionResultDto result = processEarlyTerminationCompensation(term.getCompanyId(), req, authentication);
                if (result.getStatus() == TerminationCompensationStatus.PROCESSED) {
                    totalCompensated++;
                } else if (result.getStatus() == TerminationCompensationStatus.REQUIRES_REVIEW) {
                    totalHeldForReview++;
                } else if (result.getStatus() == TerminationCompensationStatus.NO_ACTION) {
                    totalNoAction++;
                }
            } catch (Exception ex) {
                log.error("Batch compensation failed for termination [{}]: {}", term.getId(), ex.getMessage());
                totalFailed++;
            }
        }

        return BatchCompensationExecutionSummaryDto.builder()
                .batchExecutionId(batchExecutionId)
                .totalDiscovered(totalDiscovered)
                .totalEvaluated(totalEvaluated)
                .totalCompensated(totalCompensated)
                .totalHeldForReview(totalHeldForReview)
                .totalNoAction(totalNoAction)
                .totalFailed(totalFailed)
                .startedAt(startedAt)
                .completedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompensationDecisionResultDto getCompensationRecordByReference(
            Long companyId,
            String compensationReference,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication, false);
        ReferralRewardCompensationRecordEntity record = compensationRecordRepository.findByCompensationReference(compensationReference)
                .orElseThrow(() -> new ResourceNotFoundException("Compensation record not found: " + compensationReference));

        if (!record.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Unauthorized access to compensation record of another company");
        }
        return toDecisionResultDto(record);
    }

    @Override
    @Transactional(readOnly = true)
    public CompensationDecisionResultDto getCompensationRecordByPayableId(
            Long companyId,
            Long payableId,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication, false);
        ReferralRewardCompensationRecordEntity record = compensationRecordRepository.findByPayableId(payableId)
                .orElseThrow(() -> new ResourceNotFoundException("Compensation record not found for payable: " + payableId));

        if (!record.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Unauthorized access to compensation record of another company");
        }
        return toDecisionResultDto(record);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CompensationDecisionResultDto> searchCompensationRecords(
            Long companyId,
            TerminationCompensationStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication, false);
        Page<ReferralRewardCompensationRecordEntity> page = status != null
                ? compensationRecordRepository.findByCompanyIdAndStatus(companyId, status, pageable)
                : compensationRecordRepository.findByCompanyId(companyId, pageable);

        return page.map(this::toDecisionResultDto);
    }

    // ── Internal Helpers ──

    private CompensationDecisionResultDto assessFinancialImpact(
            ReferralEarlyTerminationEntity termination,
            ReferralPendingPayableEntity payable,
            ReferralRewardEscrowAllocationEntity allocation,
            ReferralRewardRetentionPolicyEntity policy,
            Long companyId
    ) {
        CompensationImpactDecisionOutcome outcome;
        TerminationCompensationStatus status;
        String explanation;

        if (termination != null && termination.getVerificationStatus() != OutcomeVerificationStatus.VERIFIED) {
            outcome = CompensationImpactDecisionOutcome.HELD_FOR_MANUAL_REVIEW;
            status = TerminationCompensationStatus.REQUIRES_REVIEW;
            explanation = "Early termination event is unverified with status: " + termination.getVerificationStatus();
        } else if (policy != null && Boolean.FALSE.equals(policy.getDisqualifyOnEarlyTermination())) {
            outcome = CompensationImpactDecisionOutcome.NO_FINANCIAL_ACTION_REQUIRED;
            status = TerminationCompensationStatus.NO_ACTION;
            explanation = "Retention policy explicitly does not disqualify rewards on early termination.";
        } else if (termination != null && (Boolean.TRUE.equals(termination.getRetentionPeriodMet())
                || (policy != null && termination.getDaysEmployed() != null && termination.getDaysEmployed() >= policy.getRetentionDays()))) {
            outcome = CompensationImpactDecisionOutcome.NO_FINANCIAL_ACTION_REQUIRED;
            status = TerminationCompensationStatus.NO_ACTION;
            explanation = "Candidate satisfied the employment retention requirement prior to termination.";
        } else if (payable.getStatus() == PendingPayableStatus.PAID) {
            outcome = CompensationImpactDecisionOutcome.RECOVERY_REQUIRED_POST_PAYOUT;
            status = TerminationCompensationStatus.REQUIRES_REVIEW;
            explanation = "Reward already disbursed to beneficiary. Manual dispute and recovery workflow required.";
        } else {
            outcome = CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED;
            status = TerminationCompensationStatus.PROCESSED;
            explanation = "Candidate departed early. Eligible for compensating reversal, forfeiture, and budget recovery.";
        }

        return CompensationDecisionResultDto.builder()
                .compensationReference("DRY-RUN-EVALUATION")
                .companyId(companyId)
                .campaignId(payable.getCampaignId())
                .referralSubmissionId(payable.getReferralSubmissionId())
                .beneficiaryUserId(payable.getBeneficiaryUserId())
                .earlyTerminationId(termination != null ? termination.getId() : null)
                .allocationId(allocation.getId())
                .payableId(payable.getId())
                .decisionOutcome(outcome)
                .status(status)
                .originalJournalId(allocation.getLedgerJournalId())
                .originalJournalNumber(allocation.getLedgerJournalNumber())
                .grossAmount(allocation.getGrossAmount())
                .netPayableAmount(allocation.getNetPayableAmount())
                .taxWithheldAmount(allocation.getWithholdingTaxAmount())
                .platformCommissionAmount(allocation.getPlatformFeeAmount())
                .currency(allocation.getCurrency())
                .budgetRestored(outcome == CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED)
                .restoredBudgetAmount(outcome == CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED ? allocation.getGrossAmount() : BigDecimal.ZERO)
                .decisionExplanation(explanation)
                .processedAt(LocalDateTime.now())
                .build();
    }

    private ReferralRewardCompensationRecordEntity createHeldRecord(
            Long companyId,
            ReferralPendingPayableEntity payable,
            ReferralRewardEscrowAllocationEntity allocation,
            ReferralEarlyTerminationEntity termination,
            ReferralRewardRetentionPolicyEntity policy,
            ProcessEarlyTerminationCompensationRequest request,
            CompensationImpactDecisionOutcome outcome,
            TerminationCompensationStatus status,
            String explanation,
            Long actorUserId
    ) {
        String compensationRef = "COMP-REC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        String idempotencyKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey()
                : "COMP-IDEM-" + payable.getId() + "-" + System.currentTimeMillis();

        ReferralRewardCompensationRecordEntity record = ReferralRewardCompensationRecordEntity.builder()
                .compensationReference(compensationRef)
                .companyId(companyId)
                .campaignId(payable.getCampaignId())
                .referralSubmissionId(payable.getReferralSubmissionId())
                .beneficiaryUserId(payable.getBeneficiaryUserId())
                .earlyTerminationId(termination != null ? termination.getId() : null)
                .allocationId(allocation != null ? allocation.getId() : null)
                .payableId(payable.getId())
                .retentionPolicyId(policy != null ? policy.getId() : null)
                .originalJournalId(allocation != null ? allocation.getLedgerJournalId() : null)
                .originalJournalNumber(allocation != null ? allocation.getLedgerJournalNumber() : null)
                .triggerType(request.getTriggerType() != null ? request.getTriggerType() : CompensationTriggerType.EARLY_TERMINATION)
                .decisionOutcome(outcome)
                .status(status)
                .grossAmount(allocation != null ? allocation.getGrossAmount() : payable.getGrossAmount())
                .netPayableAmount(allocation != null ? allocation.getNetPayableAmount() : payable.getNetPayableAmount())
                .taxWithheldAmount(allocation != null ? allocation.getWithholdingTaxAmount() : BigDecimal.ZERO)
                .platformCommissionAmount(allocation != null ? allocation.getPlatformFeeAmount() : BigDecimal.ZERO)
                .currency(payable.getCurrency())
                .budgetRestored(false)
                .restoredBudgetAmount(BigDecimal.ZERO)
                .decisionExplanation(explanation)
                .notes(request.getReason())
                .processedByUserId(actorUserId)
                .idempotencyKey(idempotencyKey)
                .correlationId(request.getCorrelationId())
                .processedAt(LocalDateTime.now())
                .build();

        return compensationRecordRepository.save(record);
    }

    private ReferralEarlyTerminationEntity resolveTermination(Long terminationId, Long submissionId, Long companyId) {
        if (terminationId != null) {
            ReferralEarlyTerminationEntity term = earlyTerminationRepository.findById(terminationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Early termination record not found with ID: " + terminationId));
            if (!term.getCompanyId().equals(companyId)) {
                throw new AccessDeniedException("Unauthorized access to termination record of another company");
            }
            return term;
        }
        if (submissionId != null) {
            List<ReferralEarlyTerminationEntity> list = earlyTerminationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId);
            if (!list.isEmpty()) {
                ReferralEarlyTerminationEntity term = list.getFirst();
                if (!term.getCompanyId().equals(companyId)) {
                    throw new AccessDeniedException("Unauthorized access to termination record of another company");
                }
                return term;
            }
        }
        return null;
    }

    private ReferralPendingPayableEntity resolvePayable(
            Long payableId,
            Long submissionId,
            ReferralEarlyTerminationEntity termination,
            Long companyId
    ) {
        if (payableId != null) {
            ReferralPendingPayableEntity p = payableRepository.findById(payableId)
                    .orElseThrow(() -> new ResourceNotFoundException("Pending payable not found with ID: " + payableId));
            if (!p.getCompanyId().equals(companyId)) {
                throw new AccessDeniedException("Unauthorized access to payable of another company");
            }
            return p;
        }

        Long targetSubId = submissionId;
        if (targetSubId == null && termination != null) {
            targetSubId = termination.getReferralSubmissionId();
        }

        if (targetSubId != null) {
            Optional<ReferralPendingPayableEntity> pOpt = payableRepository.findByReferralSubmissionId(targetSubId);
            if (pOpt.isPresent()) {
                ReferralPendingPayableEntity p = pOpt.get();
                if (!p.getCompanyId().equals(companyId)) {
                    throw new AccessDeniedException("Unauthorized access to payable of another company");
                }
                return p;
            }
        }

        throw new ResourceNotFoundException("No pending payable found for specified parameters and company: " + companyId);
    }

    private ReferralRewardEscrowAllocationEntity resolveAllocation(ReferralPendingPayableEntity payable) {
        if (payable.getAllocationId() != null) {
            return allocationRepository.findById(payable.getAllocationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Escrow allocation not found with ID: " + payable.getAllocationId()));
        }
        return allocationRepository.findByReferralSubmissionId(payable.getReferralSubmissionId())
                .orElseThrow(() -> new ResourceNotFoundException("Escrow allocation not found for submission: " + payable.getReferralSubmissionId()));
    }

    private ReferralRewardRetentionPolicyEntity resolveRetentionPolicy(Long companyId, Long campaignId) {
        if (retentionPolicyRepository == null) return null;

        if (campaignId != null) {
            Optional<ReferralRewardRetentionPolicyEntity> campaignPolicy =
                    retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(
                            companyId, campaignId, RetentionPolicyStatus.ACTIVE);
            if (campaignPolicy.isPresent()) return campaignPolicy.get();
        }

        Optional<ReferralRewardRetentionPolicyEntity> companyPolicy =
                retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdIsNullAndStatusOrderByVersionNumberDesc(
                        companyId, RetentionPolicyStatus.ACTIVE);
        if (companyPolicy.isPresent()) return companyPolicy.get();

        return retentionPolicyRepository.findFirstByCompanyIdIsNullAndCampaignIdIsNullAndStatusOrderByVersionNumberDesc(
                RetentionPolicyStatus.ACTIVE).orElse(null);
    }

    private User validateCompanyAccess(Long companyId, Authentication authentication, boolean mutation) {
        if (companyId == null || companyId <= 0) {
            throw new AccessDeniedException("A valid company scope is required");
        }
        User user = requireActiveUser(authentication);
        if (isPlatformAdmin(user)) {
            return user;
        }

        Optional<CompanyMember> member = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (member.isEmpty() || member.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("Access denied: User is not an active member of company " + companyId);
        }
        CompanyRole role = member.get().getRole();
        if (role != CompanyRole.COMPANY_ADMIN && (mutation || role != CompanyRole.RECRUITER)) {
            throw new AccessDeniedException("Insufficient company role for compensation access");
        }

        return user;
    }

    private User requireActiveUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Authenticated user is required for compensation access");
        }
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("User not authenticated"));
        if (!user.isActive() || user.isDeleted()) {
            throw new AccessDeniedException("Active user is required for compensation access");
        }
        return user;
    }

    private boolean isPlatformAdmin(User user) {
        return user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.ADMIN;
    }

    private CompensationDecisionResultDto toDecisionResultDto(ReferralRewardCompensationRecordEntity record) {
        CompensationDecisionResultDto.CompensationDecisionResultDtoBuilder builder = CompensationDecisionResultDto.builder()
                .compensationReference(record.getCompensationReference())
                .companyId(record.getCompanyId())
                .campaignId(record.getCampaignId())
                .referralSubmissionId(record.getReferralSubmissionId())
                .beneficiaryUserId(record.getBeneficiaryUserId())
                .earlyTerminationId(record.getEarlyTerminationId())
                .allocationId(record.getAllocationId())
                .payableId(record.getPayableId())
                .decisionOutcome(record.getDecisionOutcome())
                .status(record.getStatus())
                .originalJournalId(record.getOriginalJournalId())
                .originalJournalNumber(record.getOriginalJournalNumber())
                .compensatingJournalId(record.getCompensatingJournalId())
                .compensatingJournalNumber(record.getCompensatingJournalNumber())
                .grossAmount(record.getGrossAmount())
                .netPayableAmount(record.getNetPayableAmount())
                .taxWithheldAmount(record.getTaxWithheldAmount())
                .platformCommissionAmount(record.getPlatformCommissionAmount())
                .currency(record.getCurrency())
                .budgetRestored(record.getBudgetRestored())
                .restoredBudgetAmount(record.getRestoredBudgetAmount())
                .decisionExplanation(record.getDecisionExplanation())
                .processedAt(record.getProcessedAt());

        if (creditAwardIntegrationService != null && record.getPayableId() != null) {
            try {
                creditAwardIntegrationService.findCreditAwardByMonetaryPayableId(record.getPayableId())
                        .ifPresent(award -> {
                            if (record.getStatus() == com.hyrrapp.modules.referral.compensation.enums.TerminationCompensationStatus.PROCESSED) {
                                var reversedAward = creditAwardIntegrationService.reverseOrCancelCreditAward(
                                        com.hyrrapp.modules.referral.credits.dto.ReverseReferralCreditAwardRequest.builder()
                                                .creditAwardReference(award.getCreditAwardReference())
                                                .companyId(record.getCompanyId())
                                                .reversalReasonType(com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType.EARLY_EMPLOYMENT_TERMINATION)
                                                .reversalNotes(record.getDecisionExplanation())
                                                .compensationCorrelationRef(record.getCompensationReference())
                                                .idempotencyKey("COMP-SYNC-" + record.getCompensationReference())
                                                .build(),
                                        null
                                );
                                builder.creditAwardReference(reversedAward.getCreditAwardReference())
                                        .creditReversalTransactionReference(reversedAward.getLatestTransactionReference())
                                        .creditReversedQuantity(reversedAward.getReversedCreditQuantity())
                                        .creditReversalDisposition(reversedAward.getReversalDisposition() != null
                                                ? reversedAward.getReversalDisposition().name()
                                                : null);
                            }
                        });
            } catch (Exception ex) {
                log.warn("Non-fatal warning synchronizing credit award reversal during compensation result mapping: {}", ex.getMessage());
            }
        }

        return builder.build();
    }
}
