package com.hyrrapp.modules.referral.maturation.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import java.math.BigDecimal;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralEscrowAuditLogEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.repository.ReferralEscrowAuditLogRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralPendingPayableRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralRewardEscrowAllocationRepository;
import com.hyrrapp.modules.referral.hiring.entity.ReferralJoiningConfirmationEntity;
import com.hyrrapp.modules.referral.hiring.model.JoiningConfirmationStatus;
import com.hyrrapp.modules.referral.hiring.repository.ReferralJoiningConfirmationRepository;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.maturation.dto.*;
import com.hyrrapp.modules.referral.maturation.entity.ReferralRewardMaturationRecordEntity;
import com.hyrrapp.modules.referral.maturation.entity.ReferralRewardRetentionPolicyEntity;
import com.hyrrapp.modules.referral.maturation.enums.DeadlineConvention;
import com.hyrrapp.modules.referral.maturation.enums.MaturationRecordStatus;
import com.hyrrapp.modules.referral.maturation.enums.MaturationTriggerSource;
import com.hyrrapp.modules.referral.maturation.enums.RetentionPolicyStatus;
import com.hyrrapp.modules.referral.maturation.repository.ReferralRewardMaturationRecordRepository;
import com.hyrrapp.modules.referral.maturation.repository.ReferralRewardRetentionPolicyRepository;
import com.hyrrapp.modules.referral.maturation.service.ReferralRewardMaturationService;
import com.hyrrapp.modules.referral.outcome.entity.ReferralEarlyTerminationEntity;
import com.hyrrapp.modules.referral.outcome.model.OutcomeVerificationStatus;
import com.hyrrapp.modules.referral.outcome.repository.ReferralEarlyTerminationRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralRewardMaturationServiceImpl implements ReferralRewardMaturationService {

    private final ReferralPendingPayableRepository payableRepository;
    private final ReferralRewardEscrowAllocationRepository allocationRepository;
    private final ReferralRewardMaturationRecordRepository maturationRecordRepository;
    private final ReferralRewardRetentionPolicyRepository retentionPolicyRepository;
    private final ReferralSubmissionRepository submissionRepository;
    private final ReferralJoiningConfirmationRepository joiningConfirmationRepository;
    private final ReferralEarlyTerminationRepository earlyTerminationRepository;
    private final ReferralEscrowAuditLogRepository auditLogRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;

    @Autowired(required = false)
    private ReferralConcurrencyConflictRegistry conflictRegistry;

    @Autowired(required = false)
    private com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIntegrationService creditAwardIntegrationService;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RetentionPolicyDto createRetentionPolicy(
            Long companyId,
            CreateRetentionPolicyRequest request,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        ReferralRewardRetentionPolicyEntity policy = ReferralRewardRetentionPolicyEntity.builder()
                .policyCode(request.getPolicyCode().trim().toUpperCase())
                .policyName(request.getPolicyName().trim())
                .companyId(companyId)
                .campaignId(request.getCampaignId())
                .retentionDays(request.getRetentionDays())
                .requiresJoiningConfirmation(Boolean.TRUE.equals(request.getRequiresJoiningConfirmation()))
                .disqualifyOnEarlyTermination(Boolean.TRUE.equals(request.getDisqualifyOnEarlyTermination()))
                .deadlineConvention(request.getDeadlineConvention() != null ? request.getDeadlineConvention() : DeadlineConvention.END_OF_DAY)
                .timeZone(request.getTimeZone() != null ? request.getTimeZone() : "UTC")
                .description(request.getDescription())
                .status(RetentionPolicyStatus.ACTIVE)
                .effectiveFrom(LocalDateTime.now())
                .versionNumber(1)
                .createdByUserId(actorId)
                .build();

        policy = retentionPolicyRepository.save(policy);
        return toPolicyDto(policy);
    }

    @Override
    @Transactional(readOnly = true)
    public RetentionPolicyDto getEffectiveRetentionPolicy(Long companyId, Long campaignId) {
        ReferralRewardRetentionPolicyEntity entity = resolveEffectivePolicyEntity(companyId, campaignId);
        return toPolicyDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RetentionPolicyDto> getRetentionPolicies(Long companyId, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        return retentionPolicyRepository.findByCompanyId(companyId, pageable).map(this::toPolicyDto);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RewardMaturationEvaluationResultDto evaluatePayableMaturation(
            Long companyId,
            Long payableId,
            EvaluatePayableMaturationRequest request,
            Authentication authentication
    ) {
        if (authentication != null) {
            validateCompanyAccess(companyId, authentication);
        }

        // 1. Lock the pending payable deterministically
        ReferralPendingPayableEntity payable = payableRepository.findWithLockById(payableId)
                .orElseThrow(() -> new ResourceNotFoundException("Pending payable not found with ID: " + payableId));

        if (!payable.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Access denied: Payable belongs to a different company");
        }

        // 2. Check if already matured or terminal
        if (payable.getStatus() == PendingPayableStatus.READY_FOR_PAYOUT || payable.getStatus() == PendingPayableStatus.PAID) {
            Optional<ReferralRewardMaturationRecordEntity> existingRecord = maturationRecordRepository.findByPayableId(payable.getId());
            if (existingRecord.isPresent()) {
                if (conflictRegistry != null) {
                    conflictRegistry.recordIdempotencyReplay("PAY-" + payable.getId(), "Payable already matured");
                }
                return toEvaluationResult(existingRecord.get(), true);
            }
            throw new BusinessException(ErrorCode.REWARD_ALREADY_MATURED, "Reward payable is already matured: " + payable.getStatus());
        }

        if (payable.getStatus() == PendingPayableStatus.CANCELLED || payable.getStatus() == PendingPayableStatus.FORFEITED) {
            throw new BusinessException(ErrorCode.INVALID_MATURATION_STATUS_TRANSITION,
                    "Cannot mature payable in terminal state: " + payable.getStatus());
        }

        // 3. Validate associated Escrow Allocation
        ReferralRewardEscrowAllocationEntity allocation = allocationRepository.findById(payable.getAllocationId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated escrow allocation not found: " + payable.getAllocationId()));

        if (allocation.getStatus() == EscrowAllocationStatus.CANCELLED || allocation.getStatus() == EscrowAllocationStatus.RELEASED) {
            payable.setStatus(PendingPayableStatus.CANCELLED);
            payableRepository.save(payable);
            return buildDisqualifiedResult(payable, allocation, "Associated escrow allocation was cancelled or released");
        }

        // 4. Validate Referral Submission Lifecycle
        ReferralSubmissionEntity submission = submissionRepository.findById(payable.getReferralSubmissionId())
                .orElseThrow(() -> new ResourceNotFoundException("Referral submission not found: " + payable.getReferralSubmissionId()));

        if (submission.getLifecycleStatus() == ReferralLifecycleState.DISQUALIFIED
                || submission.getLifecycleStatus() == ReferralLifecycleState.CANCELLED
                || submission.getLifecycleStatus() == ReferralLifecycleState.EXPIRED) {
            payable.setStatus(PendingPayableStatus.CANCELLED);
            allocation.setStatus(EscrowAllocationStatus.CANCELLED);
            payableRepository.save(payable);
            allocationRepository.save(allocation);
            return buildDisqualifiedResult(payable, allocation, "Referral submission is disqualified or cancelled: " + submission.getLifecycleStatus());
        }

        // 5. Resolve Effective Retention Policy
        ReferralRewardRetentionPolicyEntity policy = resolveEffectivePolicyEntity(companyId, payable.getCampaignId());
        int retentionDays = policy.getRetentionDays() != null && policy.getRetentionDays() >= 0
                ? policy.getRetentionDays()
                : (payable.getRetentionDays() != null ? payable.getRetentionDays() : 90);

        // 6. Check for Early Termination or Disqualifying Events
        if (Boolean.TRUE.equals(policy.getDisqualifyOnEarlyTermination())) {
            List<ReferralEarlyTerminationEntity> terminations = earlyTerminationRepository
                    .findByReferralSubmissionIdOrderByCreatedAtDesc(submission.getId());
            for (ReferralEarlyTerminationEntity term : terminations) {
                if (term.getVerificationStatus() == OutcomeVerificationStatus.VERIFIED
                        && Boolean.FALSE.equals(term.getRetentionPeriodMet())) {
                    payable.setStatus(PendingPayableStatus.FORFEITED);
                    allocation.setStatus(EscrowAllocationStatus.FORFEITED);
                    payableRepository.save(payable);
                    allocationRepository.save(allocation);
                    return buildDisqualifiedResult(payable, allocation,
                            "Candidate early termination confirmed before retention met: " + term.getTerminationReasonCategory());
                }
            }
        }

        // 7. Authoritative Retention Start Date Determination
        LocalDate retentionStartDate;
        Long joiningConfirmationId = null;

        if (Boolean.TRUE.equals(policy.getRequiresJoiningConfirmation())) {
            List<ReferralJoiningConfirmationEntity> confirmations = joiningConfirmationRepository
                    .findByReferralSubmissionIdOrderByCreatedAtDesc(submission.getId());
            Optional<ReferralJoiningConfirmationEntity> validConf = confirmations.stream()
                    .filter(c -> c.getStatus() == JoiningConfirmationStatus.CONFIRMED && !Boolean.TRUE.equals(c.getIsSuperseded()))
                    .findFirst();

            if (validConf.isEmpty()) {
                log.info("Payable [{}] held for review: Missing confirmed joining date", payable.getId());
                return buildHeldResult(payable, allocation, policy,
                        "Authoritative candidate joining confirmation not found or not yet confirmed");
            }

            retentionStartDate = validConf.get().getActualJoiningDate();
            joiningConfirmationId = validConf.get().getId();
        } else {
            retentionStartDate = payable.getCreatedAt().toLocalDate();
        }

        // 8. Deterministic Maturity Deadline Calculation
        LocalDate deadlineDate = retentionStartDate.plusDays(retentionDays);
        LocalDateTime maturityDeadline = policy.getDeadlineConvention() == DeadlineConvention.EXACT_INSTANT
                ? deadlineDate.atStartOfDay()
                : deadlineDate.atTime(23, 59, 59);

        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        boolean isOverdue = nowUtc.isAfter(maturityDeadline) || nowUtc.isEqual(maturityDeadline);

        if (!isOverdue && !Boolean.TRUE.equals(request != null ? request.getForceEvaluation() : false)) {
            log.info("Payable [{}] premature for maturation. Deadline: [{}], Now: [{}]", payable.getId(), maturityDeadline, nowUtc);
            return RewardMaturationEvaluationResultDto.builder()
                    .payableId(payable.getId())
                    .allocationId(allocation.getId())
                    .companyId(companyId)
                    .campaignId(payable.getCampaignId())
                    .referralSubmissionId(payable.getReferralSubmissionId())
                    .beneficiaryUserId(payable.getBeneficiaryUserId())
                    .matured(false)
                    .retentionStartDate(retentionStartDate)
                    .retentionDays(retentionDays)
                    .maturationDeadline(maturityDeadline)
                    .maturedAmount(payable.getNetPayableAmount())
                    .currency(payable.getCurrency())
                    .status(MaturationRecordStatus.HELD_FOR_REVIEW)
                    .failureReason(String.format("Retention period still active. Matures on [%s]", maturityDeadline))
                    .build();
        }

        // 9. Successfully Mature the Reward!
        payable.setStatus(PendingPayableStatus.READY_FOR_PAYOUT);
        allocation.setStatus(EscrowAllocationStatus.MATURED);
        payableRepository.save(payable);
        allocationRepository.save(allocation);

        String maturationRef = "MAT-REC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        String idempotencyKey = (request != null && request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : "MAT-IDEM-" + payable.getId();

        ReferralRewardMaturationRecordEntity record = ReferralRewardMaturationRecordEntity.builder()
                .maturationReference(maturationRef)
                .payableId(payable.getId())
                .allocationId(allocation.getId())
                .companyId(companyId)
                .campaignId(payable.getCampaignId())
                .referralSubmissionId(payable.getReferralSubmissionId())
                .beneficiaryUserId(payable.getBeneficiaryUserId())
                .policyId(policy.getId())
                .policyVersion(policy.getVersionNumber() != null ? policy.getVersionNumber() : 1)
                .joiningConfirmationId(joiningConfirmationId)
                .retentionStartDate(retentionStartDate)
                .retentionDays(retentionDays)
                .maturationDeadline(maturityDeadline)
                .actualMaturedAt(LocalDateTime.now())
                .maturedAmount(payable.getNetPayableAmount())
                .currency(payable.getCurrency())
                .status(MaturationRecordStatus.MATURED)
                .ledgerJournalId(allocation.getLedgerJournalId())
                .ledgerJournalNumber(allocation.getLedgerJournalNumber())
                .idempotencyKey(idempotencyKey)
                .processedBy(authentication != null ? MaturationTriggerSource.ADMIN_MANUAL : MaturationTriggerSource.SYSTEM_SCHEDULER)
                .build();

        record = maturationRecordRepository.save(record);

        recordAudit(allocation.getId(), payable.getId(), companyId, "REWARD_MATURED",
                PendingPayableStatus.PENDING_MATURATION.name(), PendingPayableStatus.READY_FOR_PAYOUT.name(),
                resolveUserId(authentication), authentication != null ? "USER" : "SYSTEM",
                "Reward satisfied retention period and matured to READY_FOR_PAYOUT");

        return toEvaluationResult(record, true);
    }

    @Override
    @Transactional
    public BatchMaturationExecutionSummaryDto evaluateCompanyOverdueMaturationBatch(
            Long companyId,
            int batchLimit,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication);
        String batchExecutionId = "BATCH-CO-" + companyId + "-" + System.currentTimeMillis();
        long startTime = System.currentTimeMillis();

        int limit = Math.max(1, Math.min(batchLimit, 100));
        Page<ReferralPendingPayableEntity> overduePage = payableRepository
                .findByCompanyIdAndStatusAndMaturationDueDateLessThanEqual(
                        companyId,
                        PendingPayableStatus.PENDING_MATURATION,
                        LocalDateTime.now(ZoneOffset.UTC),
                        PageRequest.of(0, limit, Sort.by("id").ascending())
                );

        List<RewardMaturationEvaluationResultDto> results = new ArrayList<>();
        int maturedCount = 0;
        int heldCount = 0;
        int disqualifiedCount = 0;
        int failedCount = 0;

        for (ReferralPendingPayableEntity payable : overduePage.getContent()) {
            try {
                RewardMaturationEvaluationResultDto res = evaluatePayableMaturation(
                        companyId, payable.getId(),
                        EvaluatePayableMaturationRequest.builder().build(),
                        authentication
                );
                results.add(res);
                if (res.isMatured()) {
                    maturedCount++;
                } else if (res.getStatus() == MaturationRecordStatus.DISQUALIFIED) {
                    disqualifiedCount++;
                } else {
                    heldCount++;
                }
            } catch (Exception ex) {
                log.error("Failed to evaluate payable [{}] in company batch: {}", payable.getId(), ex.getMessage());
                failedCount++;
                results.add(RewardMaturationEvaluationResultDto.builder()
                        .payableId(payable.getId())
                        .companyId(companyId)
                        .matured(false)
                        .status(MaturationRecordStatus.HELD_FOR_REVIEW)
                        .failureReason("Batch item exception: " + ex.getMessage())
                        .build());
            }
        }

        return BatchMaturationExecutionSummaryDto.builder()
                .batchExecutionId(batchExecutionId)
                .executedAt(LocalDateTime.now())
                .totalDiscovered((int) overduePage.getTotalElements())
                .totalEvaluated(results.size())
                .totalMatured(maturedCount)
                .totalHeldOrDeferred(heldCount)
                .totalDisqualified(disqualifiedCount)
                .totalFailed(failedCount)
                .durationMs(System.currentTimeMillis() - startTime)
                .results(results)
                .build();
    }

    @Override
    @Transactional
    public BatchMaturationExecutionSummaryDto executeScheduledMaturationRun(int batchLimit) {
        String batchExecutionId = "SCHED-RUN-" + System.currentTimeMillis();
        long startTime = System.currentTimeMillis();

        int limit = Math.max(1, Math.min(batchLimit, 100));
        Page<ReferralPendingPayableEntity> overduePage = payableRepository
                .findByStatusAndMaturationDueDateLessThanEqual(
                        PendingPayableStatus.PENDING_MATURATION,
                        LocalDateTime.now(ZoneOffset.UTC),
                        PageRequest.of(0, limit, Sort.by("id").ascending())
                );

        List<RewardMaturationEvaluationResultDto> results = new ArrayList<>();
        int maturedCount = 0;
        int heldCount = 0;
        int disqualifiedCount = 0;
        int failedCount = 0;

        for (ReferralPendingPayableEntity payable : overduePage.getContent()) {
            try {
                RewardMaturationEvaluationResultDto res = evaluatePayableMaturation(
                        payable.getCompanyId(), payable.getId(),
                        EvaluatePayableMaturationRequest.builder().build(),
                        null
                );
                results.add(res);
                if (res.isMatured()) {
                    maturedCount++;
                } else if (res.getStatus() == MaturationRecordStatus.DISQUALIFIED) {
                    disqualifiedCount++;
                } else {
                    heldCount++;
                }
            } catch (Exception ex) {
                log.error("Scheduled worker error evaluating payable [{}]: {}", payable.getId(), ex.getMessage());
                failedCount++;
                results.add(RewardMaturationEvaluationResultDto.builder()
                        .payableId(payable.getId())
                        .companyId(payable.getCompanyId())
                        .matured(false)
                        .status(MaturationRecordStatus.HELD_FOR_REVIEW)
                        .failureReason("Scheduled processing error: " + ex.getMessage())
                        .build());
            }
        }

        return BatchMaturationExecutionSummaryDto.builder()
                .batchExecutionId(batchExecutionId)
                .executedAt(LocalDateTime.now())
                .totalDiscovered((int) overduePage.getTotalElements())
                .totalEvaluated(results.size())
                .totalMatured(maturedCount)
                .totalHeldOrDeferred(heldCount)
                .totalDisqualified(disqualifiedCount)
                .totalFailed(failedCount)
                .durationMs(System.currentTimeMillis() - startTime)
                .results(results)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RewardMaturationEvaluationResultDto> getMaturationRecords(
            Long companyId,
            Pageable pageable,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication);
        return maturationRecordRepository.findByCompanyId(companyId, pageable)
                .map(r -> toEvaluationResult(r, r.getStatus() == MaturationRecordStatus.MATURED));
    }

    // ── Helper methods ──

    private ReferralRewardRetentionPolicyEntity resolveEffectivePolicyEntity(Long companyId, Long campaignId) {
        if (campaignId != null) {
            Optional<ReferralRewardRetentionPolicyEntity> campOpt = retentionPolicyRepository
                    .findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(
                            companyId, campaignId, RetentionPolicyStatus.ACTIVE);
            if (campOpt.isPresent()) {
                return campOpt.get();
            }
        }

        Optional<ReferralRewardRetentionPolicyEntity> compOpt = retentionPolicyRepository
                .findFirstByCompanyIdAndCampaignIdIsNullAndStatusOrderByVersionNumberDesc(
                        companyId, RetentionPolicyStatus.ACTIVE);
        if (compOpt.isPresent()) {
            return compOpt.get();
        }

        Optional<ReferralRewardRetentionPolicyEntity> defaultOpt = retentionPolicyRepository
                .findFirstByCompanyIdIsNullAndCampaignIdIsNullAndStatusOrderByVersionNumberDesc(
                        RetentionPolicyStatus.ACTIVE);
        if (defaultOpt.isPresent()) {
            return defaultOpt.get();
        }

        // Safe platform fallback
        return ReferralRewardRetentionPolicyEntity.builder()
                .policyCode("PLATFORM_DEFAULT_90")
                .policyName("Platform Default 90-Day Retention Policy")
                .retentionDays(90)
                .versionNumber(1)
                .requiresJoiningConfirmation(true)
                .disqualifyOnEarlyTermination(true)
                .deadlineConvention(DeadlineConvention.END_OF_DAY)
                .timeZone("UTC")
                .status(RetentionPolicyStatus.ACTIVE)
                .effectiveFrom(LocalDateTime.now())
                .build();
    }

    private RewardMaturationEvaluationResultDto buildDisqualifiedResult(
            ReferralPendingPayableEntity payable,
            ReferralRewardEscrowAllocationEntity allocation,
            String reason
    ) {
        String maturationRef = "MAT-DISQ-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        ReferralRewardMaturationRecordEntity record = ReferralRewardMaturationRecordEntity.builder()
                .maturationReference(maturationRef)
                .payableId(payable.getId())
                .allocationId(allocation.getId())
                .companyId(payable.getCompanyId())
                .campaignId(payable.getCampaignId())
                .referralSubmissionId(payable.getReferralSubmissionId())
                .beneficiaryUserId(payable.getBeneficiaryUserId())
                .retentionStartDate(payable.getCreatedAt().toLocalDate())
                .retentionDays(payable.getRetentionDays() != null ? payable.getRetentionDays() : 90)
                .maturationDeadline(payable.getMaturationDueDate() != null ? payable.getMaturationDueDate() : LocalDateTime.now())
                .actualMaturedAt(LocalDateTime.now())
                .maturedAmount(BigDecimal.ZERO)
                .currency(payable.getCurrency())
                .status(MaturationRecordStatus.DISQUALIFIED)
                .reviewReason(reason)
                .idempotencyKey("MAT-DISQ-IDEM-" + payable.getId())
                .processedBy(MaturationTriggerSource.SYSTEM_SCHEDULER)
                .build();
        maturationRecordRepository.save(record);

        recordAudit(allocation.getId(), payable.getId(), payable.getCompanyId(), "REWARD_DISQUALIFIED",
                PendingPayableStatus.PENDING_MATURATION.name(), PendingPayableStatus.FORFEITED.name(),
                null, "SYSTEM", reason);

        return RewardMaturationEvaluationResultDto.builder()
                .payableId(payable.getId())
                .allocationId(allocation.getId())
                .companyId(payable.getCompanyId())
                .campaignId(payable.getCampaignId())
                .referralSubmissionId(payable.getReferralSubmissionId())
                .beneficiaryUserId(payable.getBeneficiaryUserId())
                .matured(false)
                .maturationReference(maturationRef)
                .status(MaturationRecordStatus.DISQUALIFIED)
                .failureReason(reason)
                .build();
    }

    private RewardMaturationEvaluationResultDto buildHeldResult(
            ReferralPendingPayableEntity payable,
            ReferralRewardEscrowAllocationEntity allocation,
            ReferralRewardRetentionPolicyEntity policy,
            String reason
    ) {
        return RewardMaturationEvaluationResultDto.builder()
                .payableId(payable.getId())
                .allocationId(allocation.getId())
                .companyId(payable.getCompanyId())
                .campaignId(payable.getCampaignId())
                .referralSubmissionId(payable.getReferralSubmissionId())
                .beneficiaryUserId(payable.getBeneficiaryUserId())
                .matured(false)
                .retentionDays(policy.getRetentionDays())
                .status(MaturationRecordStatus.HELD_FOR_REVIEW)
                .failureReason(reason)
                .build();
    }

    private void recordAudit(
            Long allocationId, Long payableId, Long companyId, String action,
            String prevStatus, String newStatus, Long actorId, String actorType,
            String reason
    ) {
        try {
            ReferralEscrowAuditLogEntity audit = ReferralEscrowAuditLogEntity.builder()
                    .allocationId(allocationId)
                    .payableId(payableId)
                    .companyId(companyId)
                    .action(action)
                    .previousStatus(prevStatus)
                    .newStatus(newStatus)
                    .actorId(actorId)
                    .actorType(actorType != null ? actorType : "SYSTEM")
                    .reason(reason)
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception ex) {
            log.warn("Failed to record escrow audit log: {}", ex.getMessage());
        }
    }

    private RetentionPolicyDto toPolicyDto(ReferralRewardRetentionPolicyEntity entity) {
        return RetentionPolicyDto.builder()
                .id(entity.getId())
                .policyCode(entity.getPolicyCode())
                .policyName(entity.getPolicyName())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .retentionDays(entity.getRetentionDays())
                .versionNumber(entity.getVersionNumber())
                .status(entity.getStatus())
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveUntil(entity.getEffectiveUntil())
                .requiresJoiningConfirmation(entity.getRequiresJoiningConfirmation())
                .disqualifyOnEarlyTermination(entity.getDisqualifyOnEarlyTermination())
                .deadlineConvention(entity.getDeadlineConvention())
                .timeZone(entity.getTimeZone())
                .description(entity.getDescription())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private RewardMaturationEvaluationResultDto toEvaluationResult(
            ReferralRewardMaturationRecordEntity record,
            boolean matured
    ) {
        RewardMaturationEvaluationResultDto.RewardMaturationEvaluationResultDtoBuilder builder = RewardMaturationEvaluationResultDto.builder()
                .payableId(record.getPayableId())
                .allocationId(record.getAllocationId())
                .companyId(record.getCompanyId())
                .campaignId(record.getCampaignId())
                .referralSubmissionId(record.getReferralSubmissionId())
                .beneficiaryUserId(record.getBeneficiaryUserId())
                .matured(matured)
                .maturationReference(record.getMaturationReference())
                .retentionStartDate(record.getRetentionStartDate())
                .retentionDays(record.getRetentionDays())
                .maturationDeadline(record.getMaturationDeadline())
                .maturedAmount(record.getMaturedAmount())
                .currency(record.getCurrency())
                .status(record.getStatus())
                .failureReason(record.getReviewReason());

        if (creditAwardIntegrationService != null && record.getPayableId() != null) {
            try {
                creditAwardIntegrationService.findCreditAwardByMonetaryPayableId(record.getPayableId())
                        .ifPresent(award -> {
                            if (matured && award.getLifecycleState() == com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState.PENDING) {
                                var maturedAward = creditAwardIntegrationService.maturePendingCreditAward(
                                        com.hyrrapp.modules.referral.credits.dto.MatureReferralCreditAwardRequest.builder()
                                                .creditAwardReference(award.getCreditAwardReference())
                                                .companyId(record.getCompanyId())
                                                .employmentStillActive(true)
                                                .retentionSatisfied(true)
                                                .maturationCorrelationRef(record.getMaturationReference())
                                                .idempotencyKey("MAT-SYNC-" + record.getMaturationReference())
                                                .build(),
                                        null
                                );
                                builder.creditAwardReference(maturedAward.getCreditAwardReference())
                                        .creditTransactionReference(maturedAward.getLatestTransactionReference())
                                        .creditMaturedQuantity(maturedAward.getAvailableCreditQuantity())
                                        .creditLifecycleState(maturedAward.getLifecycleState().name());
                            } else {
                                builder.creditAwardReference(award.getCreditAwardReference())
                                        .creditMaturedQuantity(award.getAvailableCreditQuantity())
                                        .creditLifecycleState(award.getLifecycleState().name());
                            }
                        });
            } catch (Exception ex) {
                log.warn("Non-fatal warning synchronizing credit award during maturation result mapping: {}", ex.getMessage());
            }
        }

        return builder.build();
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
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"));

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("User does not have access to company: " + companyId);
        }
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        return userRepository.findByEmail(authentication.getName())
                .map(User::getId)
                .orElse(null);
    }
}

