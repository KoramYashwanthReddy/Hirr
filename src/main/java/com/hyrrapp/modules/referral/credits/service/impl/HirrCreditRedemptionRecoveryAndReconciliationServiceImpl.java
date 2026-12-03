package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.billing.entity.AddonPurchaseEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.entity.JobPromotion;
import com.hyrrapp.modules.jobs.enums.JobPromotionStatus;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity.PrivilegedActionApprovalRequestEntity;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository.PrivilegedActionApprovalRequestRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Production implementation of Module 70 — Credit Redemption Failure Recovery,
 * Idempotency & Reconciliation Engine.
 *
 * Guarantees:
 * 1. Evidence-driven recovery across Modules 66–69 without duplicate credit charges or duplicate business activations.
 * 2. Explicit recovery state machine with bounded retry limits and exponential backoff.
 * 3. Cross-system reconciliation across wallets, ledger, reservations, subscriptions, add-ons, resume jobs, and recruitment campaigns.
 * 4. Separation of discrepancy detection vs. deterministic auto-repair vs. manual review escalation.
 * 5. Strict preservation of Module 61 immutable ledger semantics (compensating transactions only).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HirrCreditRedemptionRecoveryAndReconciliationServiceImpl
        implements HirrCreditRedemptionRecoveryAndReconciliationService {

    private final HirrCreditRedemptionRecoveryCaseRepository recoveryCaseRepository;
    private final HirrCreditReconciliationRunRepository reconciliationRunRepository;
    private final HirrCreditReconciliationFindingRepository reconciliationFindingRepository;

    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final HirrCreditReservationRepository reservationRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;

    private final HirrCreditSubscriptionRedemptionRepository subscriptionRedemptionRepository;
    private final HirrCreditAddonRedemptionRepository addonRedemptionRepository;
    private final HirrCreditResumeOperationRepository resumeOperationRepository;
    private final HirrCreditRecruitmentFeatureRedemptionRepository recruitmentRedemptionRepository;

    private final HirrCreditLedgerService ledgerService;
    private final HirrCreditReservationService reservationService;
    private final HirrCreditSubscriptionRedemptionService subscriptionRedemptionService;
    private final HirrCreditAddonRedemptionService addonRedemptionService;
    private final HirrCreditResumeOperationService resumeOperationService;
    private final HirrCreditRecruitmentFeatureService recruitmentFeatureService;

    private final SubscriptionRepository subscriptionRepository;
    private final AddonPurchaseRepository addonPurchaseRepository;
    private final ResumeProcessingJobRepository resumeProcessingJobRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobPromotionRepository jobPromotionRepository;
    private final ReferralCampaignRepository referralCampaignRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRecordRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final PrivilegedActionApprovalRequestRepository approvalRequestRepository;

    @Value("${hirr.credits.recovery.max-retries:3}")
    private int defaultMaxRetries = 3;

    @Value("${hirr.credits.reconciliation.stale-threshold-minutes:15}")
    private int defaultStaleThresholdMinutes = 15;

    private final AtomicBoolean scheduledRecoveryRunning = new AtomicBoolean(false);
    private final AtomicBoolean scheduledReconciliationRunning = new AtomicBoolean(false);

    // =========================================================================
    // 1. INSPECT OR SYNCHRONIZE RECOVERY CASE (Phase B — Sections 4 & 5)
    // =========================================================================

    @Override
    @Transactional
    public CreditRedemptionRecoveryCaseDto getOrSynchronizeRecoveryCase(
            String operationReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (operationReference == null || operationReference.isBlank()) {
            throw new ReferralDomainException("ERR_OPERATION_REFERENCE_REQUIRED", "operationReference is required");
        }
        String opRef = operationReference.trim();
        CreditRedemptionWorkflowType workflowType = resolveWorkflowType(opRef);

        HirrCreditRedemptionRecoveryCaseEntity recoveryCase = synchronizeRecoveryCaseFromDomainRecord(
                workflowType, opRef
        );
        verifyRecoveryCaseAccess(principal, recoveryCase);
        return toRecoveryCaseDto(recoveryCase, false);
    }

    @Override
    @Transactional(readOnly = true)
    public CreditRedemptionRecoveryCaseDto getRecoveryCaseByReference(
            String caseReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (caseReference == null || caseReference.isBlank()) {
            throw new ReferralDomainException("ERR_CASE_REFERENCE_REQUIRED", "caseReference is required");
        }
        HirrCreditRedemptionRecoveryCaseEntity recoveryCase = recoveryCaseRepository
                .findByCaseReference(caseReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Recovery case not found: " + caseReference));
        verifyRecoveryCaseAccess(principal, recoveryCase);
        return toRecoveryCaseDto(recoveryCase, false);
    }

    // =========================================================================
    // 2. EVIDENCE-DRIVEN REDEMPTION RECOVERY (Phase D — Sections 8 & 9)
    // =========================================================================

    @Override
    @Transactional
    public CreditRedemptionRecoveryCaseDto recoverRedemptionOperation(
            String operationReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (operationReference == null || operationReference.isBlank()) {
            throw new ReferralDomainException("ERR_OPERATION_REFERENCE_REQUIRED", "operationReference is required");
        }
        String opRef = operationReference.trim();
        CreditRedemptionWorkflowType workflowType = resolveWorkflowType(opRef);

        HirrCreditRedemptionRecoveryCaseEntity recoveryCase = synchronizeRecoveryCaseFromDomainRecord(
                workflowType, opRef
        );
        verifyRecoveryCaseAccess(principal, recoveryCase);

        // Lock the recovery case to prevent concurrent duplicate recovery
        recoveryCase = recoveryCaseRepository.findWithLockByWorkflowTypeAndOperationReference(workflowType, opRef)
                .orElse(recoveryCase);

        // Scenario G: Already completed / reconciled — idempotent return without repeating work
        if (recoveryCase.getRecoveryState() == CreditRedemptionRecoveryState.CREDITS_CONSUMED
                || recoveryCase.getRecoveryState() == CreditRedemptionRecoveryState.RECONCILED) {
            log.info("Idempotent recovery replay for already settled operation ref={} state={}",
                    opRef, recoveryCase.getRecoveryState());
            return toRecoveryCaseDto(recoveryCase, true);
        }

        // Check if operation is in MANUAL_REVIEW_REQUIRED and caller is not platform admin
        if (recoveryCase.getRecoveryState() == CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED
                && !isPlatformAdmin(principal)) {
            throw new ReferralDomainException("ERR_MANUAL_REVIEW_REQUIRED",
                    "Operation " + opRef + " requires authorized administrator review before further recovery");
        }

        // Check retry exhaustion limit (Section 9)
        int maxRetries = recoveryCase.getMaxRetries() != null && recoveryCase.getMaxRetries() > 0
                ? recoveryCase.getMaxRetries()
                : defaultMaxRetries;
        int currentRetries = recoveryCase.getRetryCount() != null ? recoveryCase.getRetryCount() : 0;

        if (currentRetries >= maxRetries && !isPlatformAdmin(principal)) {
            transitionRecoveryState(
                    recoveryCase,
                    CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED,
                    "RETRY_LIMIT_EXHAUSTED",
                    "Retry limit (" + maxRetries + ") exhausted for operation " + opRef
            );
            recoveryCase.setFailureClassification(RedemptionFailureClassification.AMBIGUOUS_STATE);
            recoveryCase = recoveryCaseRepository.save(recoveryCase);
            recordAuditLog(recoveryCase.getAccountPositionId(), recoveryCase.getCompanyId(), principal.getId(),
                    principal.getRole().name(), "RECOVERY_ROUTED_TO_MANUAL_REVIEW",
                    "RETRY_PENDING", "MANUAL_REVIEW_REQUIRED",
                    "Exhausted retry limit (" + maxRetries + ") for " + opRef, recoveryCase.getCaseReference());
            return toRecoveryCaseDto(recoveryCase, false);
        }

        recoveryCase.setRetryCount(currentRetries + 1);
        recoveryCase.setLastRetryAt(LocalDateTime.now());

        try {
            executeWorkflowEvidenceDrivenRecovery(recoveryCase, principal, authentication);
        } catch (ReferralDomainException domEx) {
            handleRecoveryFailure(recoveryCase, domEx.getErrorCode(), domEx.getMessage(), maxRetries);
        } catch (Exception ex) {
            handleRecoveryFailure(recoveryCase, "ERR_RECOVERY_EXECUTION_FAILED", ex.getMessage(), maxRetries);
        }

        recoveryCase = recoveryCaseRepository.save(recoveryCase);
        return toRecoveryCaseDto(recoveryCase, false);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CreditRedemptionRecoveryCaseDto> listRecoveryCases(
            Long companyId,
            CreditRedemptionRecoveryState stateFilter,
            Pageable pageable,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (companyId != null) {
            verifyCompanyReadAccess(principal, companyId);
            Page<HirrCreditRedemptionRecoveryCaseEntity> page = recoveryCaseRepository
                    .findByCompanyIdOrderByUpdatedAtDesc(companyId, pageable);
            if (stateFilter != null) {
                List<CreditRedemptionRecoveryCaseDto> filtered = page.getContent().stream()
                        .filter(c -> c.getRecoveryState() == stateFilter)
                        .map(c -> toRecoveryCaseDto(c, false))
                        .toList();
                return new PageImpl<>(filtered, pageable, filtered.size());
            }
            return page.map(c -> toRecoveryCaseDto(c, false));
        }

        if (isPlatformAdmin(principal)) {
            if (stateFilter != null) {
                return recoveryCaseRepository.findByRecoveryStateOrderByUpdatedAtDesc(stateFilter, pageable)
                        .map(c -> toRecoveryCaseDto(c, false));
            }
            return recoveryCaseRepository.findAll(pageable).map(c -> toRecoveryCaseDto(c, false));
        }

        return recoveryCaseRepository.findByOwnerUserIdOrderByUpdatedAtDesc(principal.getId(), pageable)
                .map(c -> toRecoveryCaseDto(c, false));
    }

    @Override
    @Transactional
    public int processDueRecoveryCasesBatch(
            Integer batchSize,
            Authentication authentication
    ) {
        if (authentication != null) {
            UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
            if (!isPlatformAdmin(principal)) {
                throw new UnauthorizedException("Batch recovery worker execution requires platform administrator privileges");
            }
        }

        int limit = batchSize != null && batchSize > 0 ? Math.min(batchSize, 200) : 50;
        List<CreditRedemptionRecoveryState> recoverableStates = List.of(
                CreditRedemptionRecoveryState.RETRY_PENDING,
                CreditRedemptionRecoveryState.CREDITS_RESERVED,
                CreditRedemptionRecoveryState.BUSINESS_ACTION_COMPLETED,
                CreditRedemptionRecoveryState.RELEASE_PENDING,
                CreditRedemptionRecoveryState.COMPENSATION_PENDING
        );

        List<HirrCreditRedemptionRecoveryCaseEntity> dueCases = recoveryCaseRepository.findDueForRecovery(
                recoverableStates, LocalDateTime.now(), PageRequest.of(0, limit)
        );

        int processed = 0;
        for (HirrCreditRedemptionRecoveryCaseEntity c : dueCases) {
            try {
                if (authentication != null) {
                    recoverRedemptionOperation(c.getOperationReference(), authentication);
                } else {
                    recoverCaseInternalWithoutAuthContext(c);
                }
                processed++;
            } catch (Exception ex) {
                log.warn("Batch recovery skipped/failed for operationRef={}: {}", c.getOperationReference(), ex.getMessage());
            }
        }
        return processed;
    }

    @Scheduled(fixedDelayString = "${hirr.credits.recovery.worker-interval-ms:300000}")
    @Transactional
    public void scheduledRecoveryWorkerSweep() {
        if (!scheduledRecoveryRunning.compareAndSet(false, true)) {
            return;
        }
        try {
            processDueRecoveryCasesBatch(50, null);
        } catch (Exception ex) {
            log.error("Scheduled credit redemption recovery worker encountered an error: {}", ex.getMessage());
        } finally {
            scheduledRecoveryRunning.set(false);
        }
    }

    // =========================================================================
    // 3. CROSS-SYSTEM CREDIT REDEMPTION RECONCILIATION (Phase E — Sections 10 & 11)
    // =========================================================================

    @Override
    @Transactional
    public CreditReconciliationRunResultDto executeReconciliationRun(
            ExecuteCreditReconciliationRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = authentication != null ? requireAuthenticatedPrincipal(authentication) : null;
        ExecuteCreditReconciliationRequest req = request != null ? request : new ExecuteCreditReconciliationRequest();

        // Authorization check: Company-scoped reconciliation allowed for company owner/admin or platform admin;
        // Platform-wide reconciliation allowed only for platform admin (or scheduled system runner).
        if (principal != null) {
            if (req.getCompanyId() != null) {
                verifyCompanyAdminAccess(principal, req.getCompanyId());
            } else if (req.getOwnerUserId() != null && Objects.equals(req.getOwnerUserId(), principal.getId())) {
                // User reconciling their own individual wallet
            } else if (!isPlatformAdmin(principal)) {
                throw new UnauthorizedException("Platform-wide credit reconciliation requires SUPER_ADMIN, ADMIN, or FINANCE_ADMIN privileges");
            }
        }

        String idemKey = (req.getIdempotencyKey() != null && !req.getIdempotencyKey().isBlank())
                ? req.getIdempotencyKey().trim()
                : "RECON-RUN-" + UUID.randomUUID().toString();

        // 1. Idempotency check on reconciliation run
        Optional<HirrCreditReconciliationRunEntity> existingRunOpt = reconciliationRunRepository.findByIdempotencyKey(idemKey);
        if (existingRunOpt.isPresent()) {
            HirrCreditReconciliationRunEntity existingRun = existingRunOpt.get();
            List<CreditReconciliationFindingDto> existingFindings = reconciliationFindingRepository
                    .findByRunReferenceOrderByCreatedAtAsc(existingRun.getRunReference())
                    .stream()
                    .map(this::toFindingDto)
                    .toList();
            return toRunResultDto(existingRun, existingFindings, true);
        }

        boolean autoRepair = req.getAutoRepairEnabled() == null || Boolean.TRUE.equals(req.getAutoRepairEnabled());
        int staleMinutes = req.getStaleThresholdMinutes() != null && req.getStaleThresholdMinutes() > 0
                ? req.getStaleThresholdMinutes()
                : defaultStaleThresholdMinutes;
        int batchLimit = req.getBatchLimit() != null && req.getBatchLimit() > 0
                ? Math.min(req.getBatchLimit(), 1000)
                : 200;

        String scopeType = req.getCompanyId() != null ? "COMPANY_SCOPED"
                : (req.getOwnerUserId() != null || req.getAccountPositionId() != null || req.getWalletReference() != null
                ? "WALLET_SCOPED" : "PLATFORM_WIDE");

        String runRef = "CRUN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        HirrCreditReconciliationRunEntity run = HirrCreditReconciliationRunEntity.builder()
                .runReference(runRef)
                .triggerMode(principal != null ? "ON_DEMAND" : "SCHEDULED")
                .scopeType(scopeType)
                .companyId(req.getCompanyId())
                .ownerUserId(req.getOwnerUserId())
                .accountPositionId(req.getAccountPositionId())
                .workflowFilter(req.getWorkflowFilter())
                .autoRepairEnabled(autoRepair)
                .staleThresholdMinutes(staleMinutes)
                .batchLimit(batchLimit)
                .runStatus("RUNNING")
                .idempotencyKey(idemKey)
                .correlationId(req.getCorrelationId())
                .initiatedByUserId(principal != null ? principal.getId() : null)
                .startedAt(LocalDateTime.now())
                .build();
        run = reconciliationRunRepository.saveAndFlush(run);

        List<HirrCreditReconciliationFindingEntity> runFindings = new ArrayList<>();
        int walletsScanned = 0;
        int reservationsScanned = 0;
        int redemptionsScanned = 0;

        // Resolve target wallets to scan
        List<HirrCreditAccountPositionEntity> targetWallets = resolveTargetWallets(req, batchLimit);
        walletsScanned = targetWallets.size();

        // A. Scan Wallet & Ledger Inconsistencies (Section 10.A)
        for (HirrCreditAccountPositionEntity wallet : targetWallets) {
            scanWalletAndLedgerConsistency(run, wallet, autoRepair, authentication, runFindings);
        }

        // B. Scan Reservation Inconsistencies (Section 10.B)
        List<HirrCreditReservationEntity> reservations = resolveTargetReservations(req, targetWallets, batchLimit);
        reservationsScanned = reservations.size();
        for (HirrCreditReservationEntity res : reservations) {
            scanReservationConsistency(run, res, staleMinutes, autoRepair, authentication, runFindings);
        }

        // C. Scan Subscription & Add-On Entitlement Inconsistencies (Section 10.C)
        if (req.getWorkflowFilter() == null || req.getWorkflowFilter() == CreditRedemptionWorkflowType.SUBSCRIPTION_REDEMPTION) {
            List<HirrCreditSubscriptionRedemptionEntity> subRedemptions = resolveTargetSubscriptionRedemptions(req, batchLimit);
            redemptionsScanned += subRedemptions.size();
            for (HirrCreditSubscriptionRedemptionEntity subRed : subRedemptions) {
                scanSubscriptionRedemptionConsistency(run, subRed, staleMinutes, autoRepair, authentication, runFindings);
            }
        }

        if (req.getWorkflowFilter() == null || req.getWorkflowFilter() == CreditRedemptionWorkflowType.ADDON_REDEMPTION) {
            List<HirrCreditAddonRedemptionEntity> addonRedemptions = resolveTargetAddonRedemptions(req, batchLimit);
            redemptionsScanned += addonRedemptions.size();
            for (HirrCreditAddonRedemptionEntity addonRed : addonRedemptions) {
                scanAddonRedemptionConsistency(run, addonRed, staleMinutes, autoRepair, authentication, runFindings);
            }
            scanAddonPurchasesWithoutAuthorizedRedemption(run, req, batchLimit, runFindings);
        }

        // D. Scan Resume-Processing Inconsistencies (Section 10.D)
        if (req.getWorkflowFilter() == null || req.getWorkflowFilter() == CreditRedemptionWorkflowType.RESUME_INTELLIGENCE) {
            List<HirrCreditResumeOperationEntity> resumeOps = resolveTargetResumeOperations(req, batchLimit);
            redemptionsScanned += resumeOps.size();
            for (HirrCreditResumeOperationEntity resumeOp : resumeOps) {
                scanResumeOperationConsistency(run, resumeOp, staleMinutes, autoRepair, authentication, runFindings);
            }
        }

        // E. Scan Job Campaign & Featured-Listing Inconsistencies (Section 10.E)
        if (req.getWorkflowFilter() == null || req.getWorkflowFilter() == CreditRedemptionWorkflowType.RECRUITMENT_FEATURE) {
            List<HirrCreditRecruitmentFeatureRedemptionEntity> recRedemptions = resolveTargetRecruitmentRedemptions(req, batchLimit);
            redemptionsScanned += recRedemptions.size();
            for (HirrCreditRecruitmentFeatureRedemptionEntity recRed : recRedemptions) {
                scanRecruitmentRedemptionConsistency(run, recRed, staleMinutes, autoRepair, authentication, runFindings);
            }
            scanJobPromotionsWithoutAuthorizedRedemption(run, req, batchLimit, runFindings);
        }

        // F. Scan Referral Reward & Credit Ledger Consistency (Module 98 - Section 4.3)
        if (creditAwardRecordRepository != null) {
            scanRewardAndLedgerConsistency(run, req, batchLimit, runFindings);
        }

        // G. Scan Refund & Reversal Consistency (Module 98 - Section 4.1)
        scanRefundAndReversalConsistency(run, req, batchLimit, runFindings);

        // H. Scan Transactional Outbox Consistency (Module 98 - Section 4.5)
        if (outboxEventRepository != null) {
            scanOutboxConsistency(run, staleMinutes, runFindings);
        }

        // I. Scan Administrative Dual-Control Governance Consistency (Module 98 - Section 11)
        if (approvalRequestRepository != null) {
            scanAdministrativeDualControlConsistency(run, req, batchLimit, runFindings);
        }

        // Tally counts
        int autoRepaired = (int) runFindings.stream()
                .filter(f -> f.getResolutionStatus() == CreditReconciliationFindingStatus.AUTO_REPAIRED)
                .count();
        int manualReview = (int) runFindings.stream()
                .filter(f -> f.getResolutionStatus() == CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                        || f.getResolutionStatus() == CreditReconciliationFindingStatus.OPEN)
                .count();

        run.setWalletsScanned(walletsScanned);
        run.setReservationsScanned(reservationsScanned);
        run.setRedemptionsScanned(redemptionsScanned);
        run.setInconsistenciesDetected(runFindings.size());
        run.setAutoRepairedCount(autoRepaired);
        run.setManualReviewCount(manualReview);
        run.setRunStatus(manualReview > 0 ? "COMPLETED_WITH_DISCREPANCIES" : "COMPLETED");
        run.setCompletedAt(LocalDateTime.now());
        run.setSummaryNotes("Scanned " + walletsScanned + " wallets, " + reservationsScanned + " reservations, "
                + redemptionsScanned + " redemptions. Detected " + runFindings.size()
                + " inconsistencies (" + autoRepaired + " auto-repaired, " + manualReview + " requiring review).");

        run = reconciliationRunRepository.save(run);

        recordAuditLog(
                req.getAccountPositionId(),
                req.getCompanyId(),
                principal != null ? principal.getId() : null,
                principal != null ? principal.getRole().name() : "SYSTEM_SCHEDULER",
                "EXECUTE_CREDIT_RECONCILIATION_RUN",
                "RUNNING",
                "COMPLETED",
                run.getSummaryNotes(),
                run.getRunReference()
        );

        List<CreditReconciliationFindingDto> findingDtos = runFindings.stream()
                .map(this::toFindingDto)
                .toList();
        return toRunResultDto(run, findingDtos, false);
    }

    @Scheduled(cron = "${hirr.credits.reconciliation.cron:0 15 * * * *}")
    @Transactional
    public void scheduledReconciliationSweep() {
        if (!scheduledReconciliationRunning.compareAndSet(false, true)) {
            return;
        }
        try {
            ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                    .autoRepairEnabled(true)
                    .staleThresholdMinutes(defaultStaleThresholdMinutes)
                    .batchLimit(100)
                    .idempotencyKey("SCHED-RECON-" + LocalDateTime.now().withMinute(0).withSecond(0).withNano(0))
                    .build();
            executeReconciliationRun(req, null);
        } catch (Exception ex) {
            log.error("Scheduled credit reconciliation sweep failed: {}", ex.getMessage());
        } finally {
            scheduledReconciliationRunning.set(false);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public CreditReconciliationRunResultDto getReconciliationRun(
            String runReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditReconciliationRunEntity run = reconciliationRunRepository.findByRunReference(runReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Reconciliation run not found: " + runReference));
        if (run.getCompanyId() != null) {
            verifyCompanyReadAccess(principal, run.getCompanyId());
        } else if (!isPlatformAdmin(principal)) {
            throw new UnauthorizedException("Viewing platform-wide reconciliation runs requires administrator privileges");
        }
        List<CreditReconciliationFindingDto> findings = reconciliationFindingRepository
                .findByRunReferenceOrderByCreatedAtAsc(run.getRunReference())
                .stream()
                .map(this::toFindingDto)
                .toList();
        return toRunResultDto(run, findings, false);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CreditReconciliationRunResultDto> listReconciliationRuns(
            Long companyId,
            Pageable pageable,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (companyId != null) {
            verifyCompanyReadAccess(principal, companyId);
            return reconciliationRunRepository.findByCompanyIdOrderByCreatedAtDesc(companyId, pageable)
                    .map(r -> toRunResultDto(r, Collections.emptyList(), false));
        }
        if (!isPlatformAdmin(principal)) {
            throw new UnauthorizedException("Listing platform-wide reconciliation runs requires administrator privileges");
        }
        return reconciliationRunRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(r -> toRunResultDto(r, Collections.emptyList(), false));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CreditReconciliationFindingDto> listReconciliationFindings(
            Long companyId,
            CreditReconciliationCategory categoryFilter,
            CreditReconciliationFindingStatus statusFilter,
            Pageable pageable,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (companyId != null) {
            verifyCompanyReadAccess(principal, companyId);
            Page<HirrCreditReconciliationFindingEntity> page = reconciliationFindingRepository
                    .findByCompanyIdOrderByCreatedAtDesc(companyId, pageable);
            List<CreditReconciliationFindingDto> filtered = page.getContent().stream()
                    .filter(f -> categoryFilter == null || f.getCategory() == categoryFilter)
                    .filter(f -> statusFilter == null || f.getResolutionStatus() == statusFilter)
                    .map(this::toFindingDto)
                    .toList();
            return new PageImpl<>(filtered, pageable, filtered.size());
        }
        if (!isPlatformAdmin(principal)) {
            throw new UnauthorizedException("Listing platform-wide reconciliation findings requires administrator privileges");
        }
        if (categoryFilter != null && statusFilter != null) {
            return reconciliationFindingRepository
                    .findByCategoryAndResolutionStatusOrderByCreatedAtDesc(categoryFilter, statusFilter, pageable)
                    .map(this::toFindingDto);
        }
        if (statusFilter != null) {
            return reconciliationFindingRepository
                    .findByResolutionStatusOrderByCreatedAtDesc(statusFilter, pageable)
                    .map(this::toFindingDto);
        }
        return reconciliationFindingRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(this::toFindingDto);
    }

    // =========================================================================
    // 4. RESOLVE RECONCILIATION FINDING (Phase E & F — Sections 11, 12, 16)
    // =========================================================================

    @Override
    @Transactional
    public CreditReconciliationFindingDto resolveReconciliationFinding(
            String findingReference,
            ResolveCreditReconciliationFindingRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (!isPlatformAdmin(principal)) {
            throw new UnauthorizedException("Resolving credit reconciliation findings requires SUPER_ADMIN, ADMIN, or FINANCE_ADMIN privileges");
        }
        if (findingReference == null || findingReference.isBlank()) {
            throw new ReferralDomainException("ERR_FINDING_REFERENCE_REQUIRED", "findingReference is required");
        }
        if (request == null || request.getResolutionAction() == null || request.getResolutionAction().isBlank()) {
            throw new ReferralDomainException("ERR_RESOLUTION_ACTION_REQUIRED", "resolutionAction is required");
        }

        HirrCreditReconciliationFindingEntity finding = reconciliationFindingRepository
                .findWithLockByFindingReference(findingReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Reconciliation finding not found: " + findingReference));

        // Idempotent return if already resolved
        if (finding.getResolutionStatus() == CreditReconciliationFindingStatus.AUTO_REPAIRED
                || finding.getResolutionStatus() == CreditReconciliationFindingStatus.MANUALLY_RESOLVED
                || finding.getResolutionStatus() == CreditReconciliationFindingStatus.DISMISSED_VALID_STATE) {
            log.info("Idempotent resolution replay for already resolved finding ref={} status={}",
                    finding.getFindingReference(), finding.getResolutionStatus());
            return toFindingDto(finding);
        }

        String action = request.getResolutionAction().trim().toUpperCase();
        String notes = request.getResolutionNotes() != null ? request.getResolutionNotes().trim() : "Resolved by administrator";
        String idemKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : "RESOLVE-FINDING-" + finding.getFindingReference();

        switch (action) {
            case "RELEASE_RESERVATION" -> {
                if (finding.getReservationReference() == null) {
                    throw new ReferralDomainException("ERR_MISSING_RESERVATION_REF",
                            "Finding " + finding.getFindingReference() + " has no reservationReference to release");
                }
                CreditReservationReleaseResultDto rel = reservationService.releaseReservation(
                        ReleaseCreditReservationRequest.builder()
                                .reservationReference(finding.getReservationReference())
                                .releaseReason("Reconciliation resolution for " + finding.getFindingReference() + ": " + notes)
                                .idempotencyKey(idemKey)
                                .build(),
                        authentication
                );
                finding.setCorrectiveActionTaken("RELEASED_RESERVATION");
                finding.setCorrectiveTxReference(rel.getReleaseLedgerTxReference());
                finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
            }
            case "CONSUME_RESERVATION" -> {
                if (finding.getReservationReference() == null) {
                    throw new ReferralDomainException("ERR_MISSING_RESERVATION_REF",
                            "Finding " + finding.getFindingReference() + " has no reservationReference to consume");
                }
                CreditConsumptionResultDto cons = reservationService.consumeReservation(
                        ConsumeCreditReservationRequest.builder()
                                .reservationReference(finding.getReservationReference())
                                .consumptionAmount(finding.getExpectedCredits())
                                .businessOperationReference(finding.getOperationReference())
                                .consumptionNotes("Reconciliation consumption for " + finding.getFindingReference() + ": " + notes)
                                .idempotencyKey(idemKey)
                                .build(),
                        authentication
                );
                finding.setCorrectiveActionTaken("CONSUMED_RESERVATION");
                finding.setCorrectiveTxReference(cons.getConsumptionLedgerTxReference());
                finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
            }
            case "COMPENSATE_CREDITS" -> {
                if (finding.getLedgerTxReference() == null) {
                    throw new ReferralDomainException("ERR_MISSING_LEDGER_TX_REF",
                            "Finding " + finding.getFindingReference() + " has no ledgerTxReference to reverse");
                }
                CreditTransactionReversalDto rev = reservationService.reverseTransaction(
                        ReverseCreditTransactionRequest.builder()
                                .originalTransactionReference(finding.getLedgerTxReference())
                                .reversalReasonType(CreditReversalReasonType.ENTITLEMENT_PROVISIONING_FAILURE)
                                .reversalReasonNotes("Reconciliation compensating reversal for " + finding.getFindingReference() + ": " + notes)
                                .idempotencyKey(idemKey)
                                .build(),
                        authentication
                );
                finding.setCorrectiveActionTaken("COMPENSATING_REVERSAL_ISSUED");
                finding.setCorrectiveTxReference(rev.getCompensatingTransactionReference());
                finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
            }
            case "RECONCILE_WALLET_BALANCE" -> {
                Long targetWalletId = finding.getAccountPositionId();
                if (targetWalletId == null) {
                    throw new ReferralDomainException("ERR_MISSING_WALLET_ID",
                            "Finding " + finding.getFindingReference() + " has no accountPositionId to synchronize");
                }
                HirrCreditAccountPositionEntity wallet = accountPositionRepository
                        .findWithLockById(targetWalletId)
                        .orElseThrow(() -> new ReferralNotFoundException("Wallet not found: " + targetWalletId));
                synchronizeWalletPositionWithAuthoritativeLedgerAndReservations(wallet);
                finding.setCorrectiveActionTaken("SYNCHRONIZED_WALLET_POSITION_FROM_LEDGER");
                finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
            }
            case "AUTO_REPAIR" -> {
                if (finding.getOperationReference() != null) {
                    CreditRedemptionRecoveryCaseDto rec = recoverRedemptionOperation(finding.getOperationReference(), authentication);
                    finding.setCorrectiveActionTaken("RECOVERED_OPERATION_" + rec.getRecoveryState().name());
                    finding.setCorrectiveTxReference(rec.getConsumptionTxReference() != null
                            ? rec.getConsumptionTxReference() : rec.getCompensationTxReference());
                    finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
                } else {
                    throw new ReferralDomainException("ERR_NO_OPERATION_REF_FOR_REPAIR",
                            "Finding has no operationReference for AUTO_REPAIR");
                }
            }
            case "DISMISS_AS_VALID" -> {
                finding.setCorrectiveActionTaken("DISMISSED_AS_VALID");
                finding.setResolutionStatus(CreditReconciliationFindingStatus.DISMISSED_VALID_STATE);
            }
            case "MARK_MANUALLY_RESOLVED" -> {
                finding.setCorrectiveActionTaken("MARKED_MANUALLY_RESOLVED");
                finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
            }
            case "REPAIR_MISSING_AWARD_LEDGER_TX" -> {
                Long targetAwardId = finding.getBusinessResourceId();
                if (targetAwardId != null && creditAwardRecordRepository != null) {
                    ReferralCreditAwardRecordEntity award = creditAwardRecordRepository.findById(targetAwardId)
                            .orElseThrow(() -> new ReferralNotFoundException("Award not found: " + targetAwardId));
                    Long targetWalletId = award.getAccountPositionId();
                    HirrCreditAccountPositionEntity wallet = accountPositionRepository.findWithLockById(targetWalletId)
                            .orElseThrow(() -> new ReferralNotFoundException("Wallet not found: " + targetWalletId));
                    RecordLedgerTransactionRequest txReq = RecordLedgerTransactionRequest.builder()
                            .accountPositionId(wallet.getId())
                            .accountType(wallet.getAccountType())
                            .companyId(wallet.getCompanyId())
                            .ownerUserId(wallet.getOwnerUserId())
                            .creditAwardId(award.getId())
                            .creditAwardReference(award.getCreditAwardReference())
                            .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                            .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                            .creditQuantity(award.getCreditQuantity())
                            .idempotencyKey("RECON-REPAIR-AWARD-" + award.getCreditAwardReference())
                            .reason("Reconciliation recovery of missing award ledger transaction for " + award.getCreditAwardReference())
                            .build();
                    HirrCreditLedgerTransactionDto txResp = ledgerService.recordTransaction(txReq, authentication);
                    award.setLedgerTransactionReference(txResp.getTransactionReference());
                    creditAwardRecordRepository.save(award);
                    finding.setCorrectiveActionTaken("RECORDED_MISSING_AWARD_LEDGER_TX");
                    finding.setCorrectiveTxReference(txResp.getTransactionReference());
                    finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
                } else {
                    throw new ReferralDomainException("ERR_NO_AWARD_FOR_REPAIR", "Finding has no valid award resource for repair");
                }
            }
            case "RETRY_OUTBOX_EVENT" -> {
                Long targetEventId = finding.getBusinessResourceId();
                if (targetEventId != null && outboxEventRepository != null) {
                    OutboxEvent event = outboxEventRepository.findById(targetEventId)
                            .orElseThrow(() -> new ReferralNotFoundException("Outbox event not found: " + targetEventId));
                    event.setStatus(OutboxStatus.PENDING);
                    event.setAttemptCount(0);
                    event.setFailureReason(null);
                    outboxEventRepository.save(event);
                    finding.setCorrectiveActionTaken("RESET_OUTBOX_EVENT_FOR_RETRY");
                    finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
                } else {
                    throw new ReferralDomainException("ERR_NO_EVENT_FOR_RETRY", "Finding has no valid outbox event resource");
                }
            }
            default -> throw new ReferralDomainException("ERR_INVALID_RESOLUTION_ACTION",
                    "Unsupported resolutionAction: " + action);
        }

        finding.setResolvedByUserId(principal.getId());
        finding.setResolvedAt(LocalDateTime.now());
        finding.setResolutionNotes(notes);
        finding = reconciliationFindingRepository.save(finding);

        recordAuditLog(
                finding.getAccountPositionId(),
                finding.getCompanyId(),
                principal.getId(),
                principal.getRole().name(),
                "RESOLVE_CREDIT_RECONCILIATION_FINDING",
                "OPEN",
                finding.getResolutionStatus().name(),
                "Resolved finding " + finding.getFindingReference() + " via " + action + ": " + notes,
                finding.getFindingReference()
        );

        return toFindingDto(finding);
    }

    // =========================================================================
    // 5. OPERATIONAL OBSERVABILITY SUMMARY (Phase G — Section 15)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public CreditRecoveryOperationalSummaryDto getOperationalSummary(
            Long companyId,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (companyId != null) {
            verifyCompanyReadAccess(principal, companyId);
        } else if (!isPlatformAdmin(principal)) {
            throw new UnauthorizedException("Platform-wide operational summary requires administrator privileges");
        }

        Map<String, Long> byState = new LinkedHashMap<>();
        for (CreditRedemptionRecoveryState state : CreditRedemptionRecoveryState.values()) {
            long count = companyId != null
                    ? recoveryCaseRepository.countByCompanyIdAndRecoveryState(companyId, state)
                    : recoveryCaseRepository.countByRecoveryState(state);
            byState.put(state.name(), count);
        }

        long pendingCount = byState.getOrDefault(CreditRedemptionRecoveryState.CREDITS_RESERVED.name(), 0L)
                + byState.getOrDefault(CreditRedemptionRecoveryState.BUSINESS_ACTION_PENDING.name(), 0L)
                + byState.getOrDefault(CreditRedemptionRecoveryState.BUSINESS_ACTION_COMPLETED.name(), 0L)
                + byState.getOrDefault(CreditRedemptionRecoveryState.RELEASE_PENDING.name(), 0L)
                + byState.getOrDefault(CreditRedemptionRecoveryState.COMPENSATION_PENDING.name(), 0L);

        long openFindings = companyId != null
                ? reconciliationFindingRepository.countByCompanyIdAndResolutionStatus(companyId, CreditReconciliationFindingStatus.OPEN)
                : reconciliationFindingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.OPEN);
        long manualReviewFindings = companyId != null
                ? reconciliationFindingRepository.countByCompanyIdAndResolutionStatus(companyId, CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED)
                : reconciliationFindingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED);
        long autoRepairedFindings = companyId != null
                ? reconciliationFindingRepository.countByCompanyIdAndResolutionStatus(companyId, CreditReconciliationFindingStatus.AUTO_REPAIRED)
                : reconciliationFindingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.AUTO_REPAIRED);
        long manuallyResolvedFindings = companyId != null
                ? reconciliationFindingRepository.countByCompanyIdAndResolutionStatus(companyId, CreditReconciliationFindingStatus.MANUALLY_RESOLVED)
                : reconciliationFindingRepository.countByResolutionStatus(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);

        Map<String, Long> openByCategory = new LinkedHashMap<>();
        for (CreditReconciliationCategory cat : CreditReconciliationCategory.values()) {
            long c = reconciliationFindingRepository
                    .findByCategoryAndResolutionStatusOrderByCreatedAtDesc(
                            cat, CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED, PageRequest.of(0, 1))
                    .getTotalElements()
                    + reconciliationFindingRepository
                    .findByCategoryAndResolutionStatusOrderByCreatedAtDesc(
                            cat, CreditReconciliationFindingStatus.OPEN, PageRequest.of(0, 1))
                    .getTotalElements();
            openByCategory.put(cat.name(), c);
        }

        List<CreditReconciliationRunResultDto> recentRuns = reconciliationRunRepository.findTop10ByOrderByCreatedAtDesc()
                .stream()
                .filter(r -> companyId == null || Objects.equals(r.getCompanyId(), companyId))
                .map(r -> toRunResultDto(r, Collections.emptyList(), false))
                .toList();

        return CreditRecoveryOperationalSummaryDto.builder()
                .companyId(companyId)
                .pendingRecoveryCasesCount(pendingCount)
                .retryPendingCasesCount(byState.getOrDefault(CreditRedemptionRecoveryState.RETRY_PENDING.name(), 0L))
                .manualReviewCasesCount(byState.getOrDefault(CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED.name(), 0L))
                .reconciledCasesCount(byState.getOrDefault(CreditRedemptionRecoveryState.RECONCILED.name(), 0L)
                        + byState.getOrDefault(CreditRedemptionRecoveryState.CREDITS_CONSUMED.name(), 0L))
                .failedCasesCount(byState.getOrDefault(CreditRedemptionRecoveryState.FAILED.name(), 0L))
                .openFindingsCount(openFindings)
                .manualReviewFindingsCount(manualReviewFindings)
                .autoRepairedFindingsCount(autoRepairedFindings)
                .manuallyResolvedFindingsCount(manuallyResolvedFindings)
                .recoveryCasesByState(byState)
                .openFindingsByCategory(openByCategory)
                .recentRuns(recentRuns)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    // =========================================================================
    // INTERNAL SYNCHRONIZATION & RECOVERY LOGIC ACROSS MODULES 66–69
    // =========================================================================

    private CreditRedemptionWorkflowType resolveWorkflowType(String operationReference) {
        CreditRedemptionWorkflowType byPrefix = CreditRedemptionWorkflowType.fromOperationReference(operationReference);
        if (byPrefix != null) {
            return byPrefix;
        }
        Optional<HirrCreditRedemptionRecoveryCaseEntity> existingCase = recoveryCaseRepository
                .findByOperationReference(operationReference);
        if (existingCase.isPresent()) {
            return existingCase.get().getWorkflowType();
        }
        if (subscriptionRedemptionRepository.findByRedemptionReference(operationReference).isPresent()) {
            return CreditRedemptionWorkflowType.SUBSCRIPTION_REDEMPTION;
        }
        if (addonRedemptionRepository.findByRedemptionReference(operationReference).isPresent()) {
            return CreditRedemptionWorkflowType.ADDON_REDEMPTION;
        }
        if (resumeOperationRepository.findByOperationReference(operationReference).isPresent()) {
            return CreditRedemptionWorkflowType.RESUME_INTELLIGENCE;
        }
        if (recruitmentRedemptionRepository.findByRedemptionReference(operationReference).isPresent()) {
            return CreditRedemptionWorkflowType.RECRUITMENT_FEATURE;
        }
        throw new ReferralNotFoundException("Redemption operation not found across Modules 66–69: " + operationReference);
    }

    private HirrCreditRedemptionRecoveryCaseEntity synchronizeRecoveryCaseFromDomainRecord(
            CreditRedemptionWorkflowType workflowType,
            String operationReference
    ) {
        HirrCreditRedemptionRecoveryCaseEntity recoveryCase = recoveryCaseRepository
                .findByWorkflowTypeAndOperationReference(workflowType, operationReference)
                .orElseGet(() -> HirrCreditRedemptionRecoveryCaseEntity.builder()
                        .caseReference("CREC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase())
                        .workflowType(workflowType)
                        .operationReference(operationReference)
                        .maxRetries(defaultMaxRetries)
                        .build());

        switch (workflowType) {
            case SUBSCRIPTION_REDEMPTION -> {
                HirrCreditSubscriptionRedemptionEntity sub = subscriptionRedemptionRepository
                        .findByRedemptionReference(operationReference)
                        .orElseThrow(() -> new ReferralNotFoundException("Subscription redemption not found: " + operationReference));
                recoveryCase.setOperationSubType(sub.getOperationType() != null ? sub.getOperationType().name() : "NEW_SUBSCRIPTION");
                recoveryCase.setAccountPositionId(sub.getAccountPositionId());
                recoveryCase.setWalletReference(sub.getWalletReference());
                recoveryCase.setAccountType(sub.getAccountType());
                recoveryCase.setCompanyId(sub.getCompanyId());
                recoveryCase.setOwnerUserId(sub.getOwnerUserId());
                recoveryCase.setBusinessResourceType("SUBSCRIPTION");
                recoveryCase.setBusinessResourceId(sub.getActivatedSubscriptionId() != null ? sub.getActivatedSubscriptionId() : sub.getPlanId());
                recoveryCase.setExpectedCredits(sub.getCreditsRequired());
                recoveryCase.setPricingDecisionReference(sub.getPricingDecisionReference());
                recoveryCase.setPricingPolicyCode(sub.getPricingPolicyCode());
                recoveryCase.setPricingPolicyVersion(sub.getPricingPolicyVersion());
                recoveryCase.setReservationReference(sub.getReservationReference());
                recoveryCase.setConsumptionTxReference(sub.getConsumptionTxReference());
                recoveryCase.setCompensationTxReference(sub.getCompensationTxReference());
                recoveryCase.setIdempotencyKey(sub.getIdempotencyKey());
                recoveryCase.setRequestFingerprint(sub.getRequestFingerprint());
                recoveryCase.setCorrelationId(sub.getCorrelationId());
                recoveryCase.setLastFailureCode(sub.getFailureCode());
                recoveryCase.setLastFailureReason(sub.getFailureReason());

                CreditRedemptionRecoveryState mappedState = mapSubscriptionState(sub);
                if (recoveryCase.getRecoveryState() != CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED) {
                    transitionRecoveryState(recoveryCase, mappedState, null, null);
                }
            }
            case ADDON_REDEMPTION -> {
                HirrCreditAddonRedemptionEntity addon = addonRedemptionRepository
                        .findByRedemptionReference(operationReference)
                        .orElseThrow(() -> new ReferralNotFoundException("Add-on redemption not found: " + operationReference));
                recoveryCase.setOperationSubType(addon.getAddonCode());
                recoveryCase.setAccountPositionId(addon.getAccountPositionId());
                recoveryCase.setWalletReference(addon.getWalletReference());
                recoveryCase.setAccountType(addon.getAccountType());
                recoveryCase.setCompanyId(addon.getCompanyId());
                recoveryCase.setOwnerUserId(addon.getOwnerUserId());
                recoveryCase.setBusinessResourceType("ADDON_PURCHASE");
                recoveryCase.setBusinessResourceId(addon.getAddonPurchaseId() != null ? addon.getAddonPurchaseId() : addon.getAddonId());
                recoveryCase.setExpectedCredits(addon.getCreditsRequired());
                recoveryCase.setPricingDecisionReference(addon.getPricingDecisionReference());
                recoveryCase.setPricingPolicyCode(addon.getPricingPolicyCode());
                recoveryCase.setPricingPolicyVersion(addon.getPricingPolicyVersion());
                recoveryCase.setReservationReference(addon.getReservationReference());
                recoveryCase.setConsumptionTxReference(addon.getConsumptionTxReference());
                recoveryCase.setCompensationTxReference(addon.getCompensationTxReference());
                recoveryCase.setIdempotencyKey(addon.getIdempotencyKey());
                recoveryCase.setRequestFingerprint(addon.getRequestFingerprint());
                recoveryCase.setCorrelationId(addon.getCorrelationId());
                recoveryCase.setLastFailureCode(addon.getFailureCode());
                recoveryCase.setLastFailureReason(addon.getFailureReason());

                CreditRedemptionRecoveryState mappedState = mapAddonState(addon);
                if (recoveryCase.getRecoveryState() != CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED) {
                    transitionRecoveryState(recoveryCase, mappedState, null, null);
                }
            }
            case RESUME_INTELLIGENCE -> {
                HirrCreditResumeOperationEntity resume = resumeOperationRepository
                        .findByOperationReference(operationReference)
                        .orElseThrow(() -> new ReferralNotFoundException("Resume operation not found: " + operationReference));
                recoveryCase.setOperationSubType(resume.getOperationType() != null ? resume.getOperationType().name() : null);
                recoveryCase.setAccountPositionId(resume.getAccountPositionId());
                recoveryCase.setWalletReference(resume.getWalletReference());
                recoveryCase.setAccountType(resume.getAccountType() != null ? resume.getAccountType() : HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT);
                recoveryCase.setCompanyId(resume.getCompanyId());
                recoveryCase.setOwnerUserId(resume.getOwnerUserId());
                recoveryCase.setBusinessResourceType("RESUME_DOCUMENT");
                recoveryCase.setBusinessResourceId(resume.getDocumentId());
                recoveryCase.setExpectedCredits(resume.getCreditsRequired());
                recoveryCase.setPricingDecisionReference(resume.getPricingDecisionReference());
                recoveryCase.setPricingPolicyCode(resume.getPricingPolicyCode());
                recoveryCase.setPricingPolicyVersion(resume.getPricingPolicyVersion());
                recoveryCase.setReservationReference(resume.getReservationReference());
                recoveryCase.setConsumptionTxReference(resume.getConsumptionLedgerTxRef());
                recoveryCase.setCompensationTxReference(resume.getReversalLedgerTxRef());
                recoveryCase.setIdempotencyKey(resume.getIdempotencyKey());
                recoveryCase.setRequestFingerprint(resume.getRequestFingerprint());
                recoveryCase.setCorrelationId(resume.getCorrelationId());
                recoveryCase.setLastFailureCode(resume.getFailureCode());
                recoveryCase.setLastFailureReason(resume.getFailureReason());

                CreditRedemptionRecoveryState mappedState = mapResumeState(resume);
                if (recoveryCase.getRecoveryState() != CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED) {
                    transitionRecoveryState(recoveryCase, mappedState, null, null);
                }
            }
            case RECRUITMENT_FEATURE -> {
                HirrCreditRecruitmentFeatureRedemptionEntity rec = recruitmentRedemptionRepository
                        .findByRedemptionReference(operationReference)
                        .orElseThrow(() -> new ReferralNotFoundException("Recruitment feature redemption not found: " + operationReference));
                recoveryCase.setOperationSubType(rec.getOperationType() != null ? rec.getOperationType().name() : null);
                recoveryCase.setAccountPositionId(rec.getAccountPositionId());
                recoveryCase.setWalletReference(rec.getWalletReference());
                recoveryCase.setAccountType(rec.getAccountType());
                recoveryCase.setCompanyId(rec.getCompanyId());
                recoveryCase.setOwnerUserId(rec.getOwnerUserId());
                recoveryCase.setBusinessResourceType(rec.getTargetJobId() != null ? "JOB_POSTING" : "REFERRAL_CAMPAIGN");
                recoveryCase.setBusinessResourceId(rec.getTargetJobId() != null ? rec.getTargetJobId() : rec.getTargetCampaignId());
                recoveryCase.setExpectedCredits(rec.getCreditsRequired());
                recoveryCase.setPricingDecisionReference(rec.getPricingDecisionReference());
                recoveryCase.setPricingPolicyCode(rec.getPricingPolicyCode());
                recoveryCase.setPricingPolicyVersion(rec.getPricingPolicyVersion());
                recoveryCase.setReservationReference(rec.getReservationReference());
                recoveryCase.setConsumptionTxReference(rec.getConsumptionLedgerTxRef());
                recoveryCase.setCompensationTxReference(rec.getReversalLedgerTxRef());
                recoveryCase.setIdempotencyKey(rec.getIdempotencyKey());
                recoveryCase.setRequestFingerprint(rec.getRequestFingerprint());
                recoveryCase.setCorrelationId(rec.getCorrelationId());
                recoveryCase.setLastFailureCode(rec.getFailureCode());
                recoveryCase.setLastFailureReason(rec.getFailureReason());

                CreditRedemptionRecoveryState mappedState = mapRecruitmentState(rec);
                if (recoveryCase.getRecoveryState() != CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED) {
                    transitionRecoveryState(recoveryCase, mappedState, null, null);
                }
            }
        }

        return recoveryCaseRepository.save(recoveryCase);
    }

    private void executeWorkflowEvidenceDrivenRecovery(
            HirrCreditRedemptionRecoveryCaseEntity recoveryCase,
            UserPrincipal principal,
            Authentication authentication
    ) {
        String opRef = recoveryCase.getOperationReference();
        switch (recoveryCase.getWorkflowType()) {
            case SUBSCRIPTION_REDEMPTION -> {
                SubscriptionCreditRedemptionResultDto res = subscriptionRedemptionService.retryOrRecoverRedemption(opRef, authentication);
                recoveryCase.setConsumptionTxReference(res.getConsumptionTxReference());
                recoveryCase.setCompensationTxReference(res.getCompensationTxReference());
                if (res.getRedemptionStatus() == SubscriptionRedemptionStatus.COMPLETED) {
                    transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.CREDITS_CONSUMED,
                            "RECOVERED_SUBSCRIPTION_COMPLETED", "Subscription active and credit reservation consumed");
                    recoveryCase.setReconciledAt(LocalDateTime.now());
                } else if (res.getRedemptionStatus() == SubscriptionRedemptionStatus.COMPENSATED
                        || res.getRedemptionStatus() == SubscriptionRedemptionStatus.CANCELLED
                        || res.getRedemptionStatus() == SubscriptionRedemptionStatus.FAILED) {
                    transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.RECONCILED,
                            "RECOVERED_SUBSCRIPTION_SETTLED_" + res.getRedemptionStatus().name(),
                            res.getFailureReason() != null ? res.getFailureReason() : "Subscription redemption settled cleanly");
                    recoveryCase.setReconciledAt(LocalDateTime.now());
                }
            }
            case ADDON_REDEMPTION -> {
                AddonCreditRedemptionResultDto res = addonRedemptionService.retryOrRecoverRedemption(opRef, authentication);
                recoveryCase.setConsumptionTxReference(res.getConsumptionTxReference());
                recoveryCase.setCompensationTxReference(res.getCompensationTxReference());
                if (res.getRedemptionStatus() == AddonRedemptionStatus.COMPLETED) {
                    transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.CREDITS_CONSUMED,
                            "RECOVERED_ADDON_COMPLETED", "Add-on entitlement active and credit reservation consumed");
                    recoveryCase.setReconciledAt(LocalDateTime.now());
                } else if (res.getRedemptionStatus() == AddonRedemptionStatus.COMPENSATED
                        || res.getRedemptionStatus() == AddonRedemptionStatus.CANCELLED
                        || res.getRedemptionStatus() == AddonRedemptionStatus.FAILED) {
                    transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.RECONCILED,
                            "RECOVERED_ADDON_SETTLED_" + res.getRedemptionStatus().name(),
                            res.getFailureReason() != null ? res.getFailureReason() : "Add-on redemption settled cleanly");
                    recoveryCase.setReconciledAt(LocalDateTime.now());
                }
            }
            case RESUME_INTELLIGENCE -> {
                ResumeCreditOperationResultDto res = resumeOperationService.retryOrReconcileOperation(opRef, authentication);
                recoveryCase.setConsumptionTxReference(res.getConsumptionLedgerTxRef());
                recoveryCase.setCompensationTxReference(res.getReversalLedgerTxRef());
                if (res.getOperationStatus() == ResumeCreditOperationStatus.COMPLETED) {
                    transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.CREDITS_CONSUMED,
                            "RECOVERED_RESUME_OP_COMPLETED", "Resume operation completed and billing settled");
                    recoveryCase.setReconciledAt(LocalDateTime.now());
                } else if (res.getOperationStatus() == ResumeCreditOperationStatus.PROCESSING) {
                    transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.BUSINESS_ACTION_PENDING,
                            "AWAITING_ASYNC_RESUME_JOB", "Resume processing job is still in progress");
                } else if (res.getOperationStatus() == ResumeCreditOperationStatus.FAILED
                        || res.getOperationStatus() == ResumeCreditOperationStatus.CANCELLED) {
                    transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.RECONCILED,
                            "RECOVERED_RESUME_OP_RELEASED_OR_REVERSED", "Failed resume operation reservation released or reversed");
                    recoveryCase.setReconciledAt(LocalDateTime.now());
                }
            }
            case RECRUITMENT_FEATURE -> {
                RecruitmentFeatureCreditResultDto res = recruitmentFeatureService.retryOrReconcileRedemption(opRef, authentication);
                recoveryCase.setConsumptionTxReference(res.getConsumptionLedgerTxRef());
                recoveryCase.setCompensationTxReference(res.getReversalLedgerTxRef());
                if (res.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.COMPLETED) {
                    transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.CREDITS_CONSUMED,
                            "RECOVERED_RECRUITMENT_FEATURE_COMPLETED", "Recruitment feature active and credits consumed");
                    recoveryCase.setReconciledAt(LocalDateTime.now());
                } else if (res.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.FAILED
                        || res.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.CANCELLED) {
                    transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.RECONCILED,
                            "RECOVERED_RECRUITMENT_FEATURE_SETTLED_" + res.getRedemptionStatus().name(),
                            res.getFailureReason() != null ? res.getFailureReason() : "Recruitment redemption settled cleanly");
                    recoveryCase.setReconciledAt(LocalDateTime.now());
                }
            }
        }
    }

    private void recoverCaseInternalWithoutAuthContext(HirrCreditRedemptionRecoveryCaseEntity c) {
        if (c.getReservationReference() == null) {
            return;
        }
        Optional<HirrCreditReservationEntity> resOpt = reservationRepository.findByReservationReference(c.getReservationReference());
        if (resOpt.isEmpty()) {
            return;
        }
        HirrCreditReservationEntity res = resOpt.get();
        if (res.getReservationState() == CreditReservationState.CONSUMED) {
            c.setConsumptionTxReference(res.getConsumptionTxReference());
            transitionRecoveryState(c, CreditRedemptionRecoveryState.CREDITS_CONSUMED,
                    "VERIFIED_RESERVATION_CONSUMED", "Reservation already consumed in ledger");
            c.setReconciledAt(LocalDateTime.now());
            recoveryCaseRepository.save(c);
        } else if (res.getReservationState() == CreditReservationState.RELEASED
                || res.getReservationState() == CreditReservationState.EXPIRED) {
            c.setReleaseTxReference(res.getReleaseTxReference());
            transitionRecoveryState(c, CreditRedemptionRecoveryState.RECONCILED,
                    "VERIFIED_RESERVATION_RELEASED", "Reservation released/expired cleanly");
            c.setReconciledAt(LocalDateTime.now());
            recoveryCaseRepository.save(c);
        }
    }

    private void handleRecoveryFailure(
            HirrCreditRedemptionRecoveryCaseEntity recoveryCase,
            String errorCode,
            String errorMessage,
            int maxRetries
    ) {
        recoveryCase.setLastFailureCode(errorCode != null ? errorCode : "ERR_RECOVERY_FAILED");
        recoveryCase.setLastFailureReason(errorMessage);

        boolean isPermanent = errorCode != null && (
                errorCode.contains("INELIGIBLE")
                        || errorCode.contains("MISMATCH")
                        || errorCode.contains("TAMPERING")
                        || errorCode.contains("NOT_ACTIVE")
                        || errorCode.contains("FROZEN")
        );

        if (isPermanent) {
            recoveryCase.setFailureClassification(RedemptionFailureClassification.PERMANENT_BUSINESS_RULE);
            transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.FAILED,
                    "PERMANENT_BUSINESS_RULE_FAILURE", errorMessage);
            return;
        }

        if (recoveryCase.getRetryCount() >= maxRetries) {
            recoveryCase.setFailureClassification(RedemptionFailureClassification.AMBIGUOUS_STATE);
            transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED,
                    "RETRY_LIMIT_EXHAUSTED", "Retries exhausted (" + recoveryCase.getRetryCount() + "/" + maxRetries + "): " + errorMessage);
        } else {
            recoveryCase.setFailureClassification(RedemptionFailureClassification.TRANSIENT);
            long backoffMinutes = (long) Math.pow(2, Math.max(1, recoveryCase.getRetryCount()));
            recoveryCase.setNextRetryAt(LocalDateTime.now().plusMinutes(backoffMinutes));
            transitionRecoveryState(recoveryCase, CreditRedemptionRecoveryState.RETRY_PENDING,
                    "SCHEDULED_BOUNDED_RETRY", "Scheduled retry #" + recoveryCase.getRetryCount() + " in " + backoffMinutes + "m: " + errorMessage);
        }
    }

    private void transitionRecoveryState(
            HirrCreditRedemptionRecoveryCaseEntity recoveryCase,
            CreditRedemptionRecoveryState targetState,
            String actionTaken,
            String notes
    ) {
        if (targetState == null) {
            return;
        }
        CreditRedemptionRecoveryState current = recoveryCase.getRecoveryState();
        if (current != null && !current.canTransitionTo(targetState)) {
            throw new ReferralDomainException("ERR_ILLEGAL_RECOVERY_STATE_TRANSITION",
                    "Illegal credit recovery state transition from " + current + " to " + targetState
                            + " for operation " + recoveryCase.getOperationReference());
        }
        if (current != targetState) {
            recoveryCase.setPreviousRecoveryState(current);
            recoveryCase.setRecoveryState(targetState);
        }
        if (actionTaken != null) {
            recoveryCase.setRecoveryActionTaken(actionTaken);
        }
        if (notes != null) {
            recoveryCase.setRecoveryNotes(notes);
        }
    }

    // =========================================================================
    // INTERNAL RECONCILIATION SCANNERS (Section 10 Categories A–F)
    // =========================================================================

    private void scanWalletAndLedgerConsistency(
            HirrCreditReconciliationRunEntity run,
            HirrCreditAccountPositionEntity wallet,
            boolean autoRepair,
            Authentication authentication,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        // 1. Compare wallet.reservedCredits with active RESERVED reservations sum
        Page<HirrCreditReservationEntity> walletResPage = reservationRepository
                .findByAccountPositionIdOrderByCreatedAtDesc(wallet.getId(), PageRequest.of(0, 500));
        BigDecimal activeReservedSum = walletResPage.getContent().stream()
                .filter(r -> r.getReservationState() == CreditReservationState.RESERVED)
                .map(HirrCreditReservationEntity::getRemainingReservedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal walletReserved = (wallet.getReservedCredits() != null ? wallet.getReservedCredits() : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        if (walletReserved.compareTo(activeReservedSum) != 0) {
            String discKey = "WALLET_RES_MISMATCH:" + wallet.getAccountReference() + ":" + walletReserved + ":" + activeReservedSum;
            HirrCreditReconciliationFindingEntity finding = recordOrUpdateFinding(
                    run,
                    discKey,
                    CreditReconciliationCategory.WALLET_AND_LEDGER,
                    "WALLET_RESERVED_TOTAL_MISMATCH",
                    "HIGH",
                    null,
                    wallet.getId(),
                    wallet.getAccountReference(),
                    wallet.getCompanyId(),
                    wallet.getOwnerUserId(),
                    null,
                    null,
                    wallet.getLastTransactionReference(),
                    "WALLET",
                    wallet.getId(),
                    activeReservedSum,
                    walletReserved,
                    walletReserved.subtract(activeReservedSum),
                    "Wallet reservedCredits (" + walletReserved + ") does not match sum of active RESERVED holds (" + activeReservedSum + ")",
                    "walletRef=" + wallet.getAccountReference() + ", walletReserved=" + walletReserved + ", activeHoldsSum=" + activeReservedSum,
                    CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
            );
            runFindings.add(finding);
        }

        // 2. Compare wallet balances with latest committed ledger transaction snapshot
        List<HirrCreditLedgerTransactionEntity> txs = ledgerTransactionRepository
                .findByAccountPositionIdOrderByCreatedAtDesc(wallet.getId());
        if (!txs.isEmpty()) {
            HirrCreditLedgerTransactionEntity latestTx = txs.get(0);
            BigDecimal txAvailAfter = latestTx.getAvailableAfter().setScale(2, RoundingMode.HALF_UP);
            BigDecimal walletAvail = wallet.getAvailableCredits().setScale(2, RoundingMode.HALF_UP);
            if (walletAvail.compareTo(txAvailAfter) != 0) {
                String discKey = "WALLET_LEDGER_AVAIL_MISMATCH:" + wallet.getAccountReference() + ":" + latestTx.getTransactionReference();
                HirrCreditReconciliationFindingEntity finding = recordOrUpdateFinding(
                        run,
                        discKey,
                        CreditReconciliationCategory.WALLET_AND_LEDGER,
                        "WALLET_LEDGER_BALANCE_MISMATCH",
                        "CRITICAL",
                        null,
                        wallet.getId(),
                        wallet.getAccountReference(),
                        wallet.getCompanyId(),
                        wallet.getOwnerUserId(),
                        null,
                        null,
                        latestTx.getTransactionReference(),
                        "WALLET",
                        wallet.getId(),
                        txAvailAfter,
                        walletAvail,
                        walletAvail.subtract(txAvailAfter),
                        "Wallet availableCredits (" + walletAvail + ") diverges from latest committed ledger snapshot (" + txAvailAfter + ")",
                        "latestTxRef=" + latestTx.getTransactionReference() + ", txAvailableAfter=" + txAvailAfter + ", walletAvailable=" + walletAvail,
                        CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                );
                runFindings.add(finding);
            }
        }
    }

    private void scanReservationConsistency(
            HirrCreditReconciliationRunEntity run,
            HirrCreditReservationEntity res,
            int staleMinutes,
            boolean autoRepair,
            Authentication authentication,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        String opRef = res.getBusinessOperationReference();

        // 1. Check if reservation references a non-existent redemption operation (Orphan Reservation)
        if (opRef != null && !opRef.isBlank() && isRedemptionWorkflowReference(opRef)) {
            boolean exists = doesRedemptionOperationExist(opRef);
            if (!exists && res.getReservationState() == CreditReservationState.RESERVED) {
                String discKey = "ORPHAN_RESERVATION:" + res.getReservationReference();
                HirrCreditReconciliationFindingEntity finding = recordOrUpdateFinding(
                        run,
                        discKey,
                        CreditReconciliationCategory.RESERVATION_INCONSISTENCY,
                        "ORPHAN_RESERVATION",
                        "HIGH",
                        CreditRedemptionWorkflowType.fromOperationReference(opRef),
                        res.getAccountPositionId(),
                        res.getWalletReference(),
                        res.getCompanyId(),
                        res.getOwnerUserId(),
                        opRef,
                        res.getReservationReference(),
                        res.getReservationTxReference(),
                        "CREDIT_RESERVATION",
                        res.getId(),
                        BigDecimal.ZERO,
                        res.getReservedCreditAmount(),
                        res.getReservedCreditAmount(),
                        "Active credit reservation " + res.getReservationReference() + " references missing operation " + opRef,
                        "reservationRef=" + res.getReservationReference() + ", missingOpRef=" + opRef,
                        CreditReconciliationFindingStatus.OPEN
                );

                if (autoRepair && finding.getResolutionStatus() == CreditReconciliationFindingStatus.OPEN) {
                    try {
                        CreditReservationReleaseResultDto rel = reservationService.releaseReservation(
                                ReleaseCreditReservationRequest.builder()
                                        .reservationReference(res.getReservationReference())
                                        .releaseReason("Auto-repaired orphan reservation with no matching redemption record (" + opRef + ")")
                                        .idempotencyKey("AUTO-REL-ORPHAN-" + res.getReservationReference())
                                        .build(),
                                authentication
                        );
                        finding.setResolutionStatus(CreditReconciliationFindingStatus.AUTO_REPAIRED);
                        finding.setCorrectiveActionTaken("RELEASED_ORPHAN_RESERVATION");
                        finding.setCorrectiveTxReference(rel.getReleaseLedgerTxReference());
                        finding.setResolvedAt(LocalDateTime.now());
                        finding = reconciliationFindingRepository.save(finding);
                    } catch (Exception ex) {
                        finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED);
                        finding = reconciliationFindingRepository.save(finding);
                    }
                }
                runFindings.add(finding);
            }
        }

        // 2. Check if reservation consumedCreditAmount matches linked consumption ledger transaction
        if (res.getReservationState() == CreditReservationState.CONSUMED && res.getConsumptionTxReference() != null) {
            Optional<HirrCreditLedgerTransactionEntity> txOpt = ledgerTransactionRepository
                    .findByTransactionReference(res.getConsumptionTxReference());
            if (txOpt.isEmpty()) {
                String discKey = "RES_MISSING_CONS_TX:" + res.getReservationReference();
                runFindings.add(recordOrUpdateFinding(
                        run, discKey, CreditReconciliationCategory.RESERVATION_INCONSISTENCY,
                        "MISSING_LEDGER_TRANSACTION_REFERENCE", "CRITICAL",
                        CreditRedemptionWorkflowType.fromOperationReference(opRef),
                        res.getAccountPositionId(), res.getWalletReference(), res.getCompanyId(), res.getOwnerUserId(),
                        opRef, res.getReservationReference(), res.getConsumptionTxReference(),
                        "CREDIT_RESERVATION", res.getId(),
                        res.getConsumedCreditAmount(), BigDecimal.ZERO, res.getConsumedCreditAmount(),
                        "Consumed reservation " + res.getReservationReference() + " references missing ledger tx " + res.getConsumptionTxReference(),
                        "reservationRef=" + res.getReservationReference() + ", missingTxRef=" + res.getConsumptionTxReference(),
                        CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                ));
            } else {
                HirrCreditLedgerTransactionEntity tx = txOpt.get();
                if (tx.getCreditQuantity().compareTo(res.getConsumedCreditAmount()) != 0) {
                    String discKey = "RES_LEDGER_AMT_MISMATCH:" + res.getReservationReference();
                    runFindings.add(recordOrUpdateFinding(
                            run, discKey, CreditReconciliationCategory.RESERVATION_INCONSISTENCY,
                            "RESERVATION_LEDGER_AMOUNT_MISMATCH", "CRITICAL",
                            CreditRedemptionWorkflowType.fromOperationReference(opRef),
                            res.getAccountPositionId(), res.getWalletReference(), res.getCompanyId(), res.getOwnerUserId(),
                            opRef, res.getReservationReference(), res.getConsumptionTxReference(),
                            "CREDIT_RESERVATION", res.getId(),
                            res.getConsumedCreditAmount(), tx.getCreditQuantity(),
                            tx.getCreditQuantity().subtract(res.getConsumedCreditAmount()),
                            "Reservation consumed amount (" + res.getConsumedCreditAmount() + ") disagrees with ledger tx amount (" + tx.getCreditQuantity() + ")",
                            "reservationRef=" + res.getReservationReference() + ", txRef=" + tx.getTransactionReference(),
                            CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                    ));
                }
            }
        }
    }

    private void scanSubscriptionRedemptionConsistency(
            HirrCreditReconciliationRunEntity run,
            HirrCreditSubscriptionRedemptionEntity subRed,
            int staleMinutes,
            boolean autoRepair,
            Authentication authentication,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        Optional<HirrCreditReservationEntity> resOpt = subRed.getReservationReference() != null
                ? reservationRepository.findByReservationReference(subRed.getReservationReference())
                : Optional.empty();

        // Check cross-tenant reservation mismatch
        if (resOpt.isPresent()) {
            HirrCreditReservationEntity res = resOpt.get();
            if (!Objects.equals(res.getAccountPositionId(), subRed.getAccountPositionId())
                    || !Objects.equals(res.getCompanyId(), subRed.getCompanyId())) {
                String discKey = "SUB_CROSS_TENANT_RES:" + subRed.getRedemptionReference();
                runFindings.add(recordOrUpdateFinding(
                        run, discKey, CreditReconciliationCategory.RESERVATION_INCONSISTENCY,
                        "CROSS_TENANT_RESERVATION_MISMATCH", "CRITICAL",
                        CreditRedemptionWorkflowType.SUBSCRIPTION_REDEMPTION,
                        subRed.getAccountPositionId(), subRed.getWalletReference(), subRed.getCompanyId(), subRed.getOwnerUserId(),
                        subRed.getRedemptionReference(), res.getReservationReference(), subRed.getConsumptionTxReference(),
                        "SUBSCRIPTION", subRed.getActivatedSubscriptionId(),
                        subRed.getCreditsRequired(), res.getReservedCreditAmount(), BigDecimal.ZERO,
                        "Subscription redemption " + subRed.getRedemptionReference() + " references reservation belonging to another wallet/tenant",
                        "redemptionAccount=" + subRed.getAccountPositionId() + ", reservationAccount=" + res.getAccountPositionId(),
                        CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                ));
                return;
            }
        }

        // Check COMPLETED subscription redemption without active subscription entitlement
        if (subRed.getRedemptionStatus() == SubscriptionRedemptionStatus.COMPLETED) {
            boolean subExists = subRed.getActivatedSubscriptionId() != null
                    && subscriptionRepository.findById(subRed.getActivatedSubscriptionId()).isPresent();
            if (!subExists) {
                String discKey = "SUB_COMP_NO_ENTITLEMENT:" + subRed.getRedemptionReference();
                runFindings.add(recordOrUpdateFinding(
                        run, discKey, CreditReconciliationCategory.ENTITLEMENT_INCONSISTENCY,
                        "SUBSCRIPTION_REDEMPTION_WITHOUT_ENTITLEMENT", "CRITICAL",
                        CreditRedemptionWorkflowType.SUBSCRIPTION_REDEMPTION,
                        subRed.getAccountPositionId(), subRed.getWalletReference(), subRed.getCompanyId(), subRed.getOwnerUserId(),
                        subRed.getRedemptionReference(), subRed.getReservationReference(), subRed.getConsumptionTxReference(),
                        "SUBSCRIPTION", subRed.getPlanId(),
                        subRed.getCreditsRequired(), subRed.getCreditsRequired(), subRed.getCreditsRequired(),
                        "Subscription redemption " + subRed.getRedemptionReference() + " is marked COMPLETED but has no persisted SubscriptionEntity",
                        "redemptionRef=" + subRed.getRedemptionReference() + ", activatedSubscriptionId=" + subRed.getActivatedSubscriptionId(),
                        CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                ));
            } else if (resOpt.isPresent() && resOpt.get().getReservationState() == CreditReservationState.RESERVED) {
                // Subscription is active, but reservation is still RESERVED
                String discKey = "SUB_ACTIVE_RES_STILL_HELD:" + subRed.getRedemptionReference();
                HirrCreditReconciliationFindingEntity finding = recordOrUpdateFinding(
                        run, discKey, CreditReconciliationCategory.RESERVATION_INCONSISTENCY,
                        "STALE_RESERVED_AFTER_COMPLETION", "HIGH",
                        CreditRedemptionWorkflowType.SUBSCRIPTION_REDEMPTION,
                        subRed.getAccountPositionId(), subRed.getWalletReference(), subRed.getCompanyId(), subRed.getOwnerUserId(),
                        subRed.getRedemptionReference(), subRed.getReservationReference(), null,
                        "SUBSCRIPTION", subRed.getActivatedSubscriptionId(),
                        subRed.getCreditsRequired(), BigDecimal.ZERO, subRed.getCreditsRequired(),
                        "Subscription " + subRed.getActivatedSubscriptionId() + " is active, but reservation " + subRed.getReservationReference() + " remains RESERVED",
                        "redemptionRef=" + subRed.getRedemptionReference(),
                        CreditReconciliationFindingStatus.OPEN
                );
                if (autoRepair && finding.getResolutionStatus() == CreditReconciliationFindingStatus.OPEN) {
                    try {
                        CreditConsumptionResultDto cons = reservationService.consumeReservation(
                                ConsumeCreditReservationRequest.builder()
                                        .reservationReference(subRed.getReservationReference())
                                        .consumptionAmount(subRed.getCreditsRequired())
                                        .businessOperationReference(subRed.getRedemptionReference())
                                        .consumptionNotes("Auto-repaired unconsumed reservation for completed subscription redemption " + subRed.getRedemptionReference())
                                        .idempotencyKey("AUTO-CONS-SUB-" + subRed.getRedemptionReference())
                                        .build(),
                                authentication
                        );
                        subRed.setConsumptionTxReference(cons.getConsumptionLedgerTxReference());
                        subscriptionRedemptionRepository.save(subRed);
                        finding.setResolutionStatus(CreditReconciliationFindingStatus.AUTO_REPAIRED);
                        finding.setCorrectiveActionTaken("CONSUMED_PENDING_RESERVATION");
                        finding.setCorrectiveTxReference(cons.getConsumptionLedgerTxReference());
                        finding.setResolvedAt(LocalDateTime.now());
                        finding = reconciliationFindingRepository.save(finding);
                    } catch (Exception ex) {
                        finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED);
                        finding = reconciliationFindingRepository.save(finding);
                    }
                }
                runFindings.add(finding);
            }
        }
    }

    private void scanAddonRedemptionConsistency(
            HirrCreditReconciliationRunEntity run,
            HirrCreditAddonRedemptionEntity addonRed,
            int staleMinutes,
            boolean autoRepair,
            Authentication authentication,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        if (addonRed.getRedemptionStatus() == AddonRedemptionStatus.COMPLETED) {
            boolean purchaseExists = addonRed.getAddonPurchaseId() != null
                    && addonPurchaseRepository.findById(addonRed.getAddonPurchaseId()).isPresent();
            if (!purchaseExists) {
                String discKey = "ADDON_COMP_NO_PURCHASE:" + addonRed.getRedemptionReference();
                runFindings.add(recordOrUpdateFinding(
                        run, discKey, CreditReconciliationCategory.ENTITLEMENT_INCONSISTENCY,
                        "ADDON_PURCHASE_MISMATCH", "CRITICAL",
                        CreditRedemptionWorkflowType.ADDON_REDEMPTION,
                        addonRed.getAccountPositionId(), addonRed.getWalletReference(), addonRed.getCompanyId(), addonRed.getOwnerUserId(),
                        addonRed.getRedemptionReference(), addonRed.getReservationReference(), addonRed.getConsumptionTxReference(),
                        "ADDON_PURCHASE", addonRed.getAddonId(),
                        addonRed.getCreditsRequired(), addonRed.getCreditsRequired(), addonRed.getCreditsRequired(),
                        "Add-on redemption " + addonRed.getRedemptionReference() + " is marked COMPLETED but AddonPurchaseEntity is missing",
                        "redemptionRef=" + addonRed.getRedemptionReference() + ", addonPurchaseId=" + addonRed.getAddonPurchaseId(),
                        CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                ));
            }
        }
    }

    private void scanAddonPurchasesWithoutAuthorizedRedemption(
            HirrCreditReconciliationRunEntity run,
            ExecuteCreditReconciliationRequest req,
            int batchLimit,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        List<AddonPurchaseEntity> purchases = addonPurchaseRepository.findAll(PageRequest.of(0, batchLimit)).getContent();
        for (AddonPurchaseEntity p : purchases) {
            if (p.getRedemptionReference() != null && p.getRedemptionReference().startsWith("CARED-")) {
                Optional<HirrCreditAddonRedemptionEntity> redOpt = addonRedemptionRepository
                        .findByRedemptionReference(p.getRedemptionReference());
                if (redOpt.isEmpty() || redOpt.get().getRedemptionStatus() == AddonRedemptionStatus.FAILED
                        || redOpt.get().getRedemptionStatus() == AddonRedemptionStatus.CANCELLED) {
                    String discKey = "ADDON_ENT_WITHOUT_REDEMPTION:" + p.getId() + ":" + p.getRedemptionReference();
                    runFindings.add(recordOrUpdateFinding(
                            run, discKey, CreditReconciliationCategory.ENTITLEMENT_INCONSISTENCY,
                            "ENTITLEMENT_WITHOUT_AUTHORIZED_REDEMPTION", "CRITICAL",
                            CreditRedemptionWorkflowType.ADDON_REDEMPTION,
                            null, null,
                            p.getAudience() == com.hyrrapp.modules.billing.entity.PlanAudience.COMPANY ? p.getAccountId() : null,
                            p.getAudience() == com.hyrrapp.modules.billing.entity.PlanAudience.INDIVIDUAL_USER ? p.getAccountId() : null,
                            p.getRedemptionReference(), null, null,
                            "ADDON_PURCHASE", p.getId(),
                            BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                            "Active AddonPurchase #" + p.getId() + " references missing or failed credit redemption " + p.getRedemptionReference(),
                            "addonPurchaseId=" + p.getId() + ", redemptionRef=" + p.getRedemptionReference(),
                            CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                    ));
                }
            }
        }
    }

    private void scanResumeOperationConsistency(
            HirrCreditReconciliationRunEntity run,
            HirrCreditResumeOperationEntity resumeOp,
            int staleMinutes,
            boolean autoRepair,
            Authentication authentication,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        // 1. Included quota / add-on operation unexpectedly charged wallet credits
        if ((resumeOp.getBillingMode() == ResumeOperationBillingMode.INCLUDED_SUBSCRIPTION_QUOTA
                || resumeOp.getBillingMode() == ResumeOperationBillingMode.INCLUDED_ADDON_ENTITLEMENT)
                && resumeOp.getCreditsConsumed() != null
                && resumeOp.getCreditsConsumed().compareTo(BigDecimal.ZERO) > 0) {
            String discKey = "RESUME_QUOTA_CHARGED_CREDITS:" + resumeOp.getOperationReference();
            runFindings.add(recordOrUpdateFinding(
                    run, discKey, CreditReconciliationCategory.RESUME_PROCESSING_INCONSISTENCY,
                    "CHARGED_WHEN_COVERED_BY_INCLUDED_QUOTA", "CRITICAL",
                    CreditRedemptionWorkflowType.RESUME_INTELLIGENCE,
                    resumeOp.getAccountPositionId(), resumeOp.getWalletReference(), resumeOp.getCompanyId(), resumeOp.getOwnerUserId(),
                    resumeOp.getOperationReference(), resumeOp.getReservationReference(), resumeOp.getConsumptionLedgerTxRef(),
                    "RESUME_DOCUMENT", resumeOp.getDocumentId(),
                    BigDecimal.ZERO, resumeOp.getCreditsConsumed(), resumeOp.getCreditsConsumed(),
                    "Resume operation " + resumeOp.getOperationReference() + " with billingMode=" + resumeOp.getBillingMode()
                            + " unexpectedly consumed " + resumeOp.getCreditsConsumed() + " wallet credits",
                    "operationRef=" + resumeOp.getOperationReference() + ", billingMode=" + resumeOp.getBillingMode(),
                    CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
            ));
        }

        // 2. Completed CREDIT_PAID resume operation without credit consumption
        if (resumeOp.getBillingMode() == ResumeOperationBillingMode.CREDIT_PAID
                && resumeOp.getOperationStatus() == ResumeCreditOperationStatus.COMPLETED
                && (resumeOp.getCreditsConsumed() == null || resumeOp.getCreditsConsumed().compareTo(BigDecimal.ZERO) == 0)
                && resumeOp.getReservationReference() != null) {
            String discKey = "RESUME_COMP_NO_CONSUMPTION:" + resumeOp.getOperationReference();
            HirrCreditReconciliationFindingEntity finding = recordOrUpdateFinding(
                    run, discKey, CreditReconciliationCategory.RESUME_PROCESSING_INCONSISTENCY,
                    "COMPLETED_BILLABLE_RESUME_WITHOUT_CONSUMPTION", "HIGH",
                    CreditRedemptionWorkflowType.RESUME_INTELLIGENCE,
                    resumeOp.getAccountPositionId(), resumeOp.getWalletReference(), resumeOp.getCompanyId(), resumeOp.getOwnerUserId(),
                    resumeOp.getOperationReference(), resumeOp.getReservationReference(), null,
                    "RESUME_DOCUMENT", resumeOp.getDocumentId(),
                    resumeOp.getCreditsRequired(), BigDecimal.ZERO, resumeOp.getCreditsRequired(),
                    "Completed credit-paid resume operation " + resumeOp.getOperationReference() + " has unconsumed reservation " + resumeOp.getReservationReference(),
                    "operationRef=" + resumeOp.getOperationReference() + ", reservationRef=" + resumeOp.getReservationReference(),
                    CreditReconciliationFindingStatus.OPEN
            );
            if (autoRepair && finding.getResolutionStatus() == CreditReconciliationFindingStatus.OPEN) {
                try {
                    CreditConsumptionResultDto cons = reservationService.consumeReservation(
                            ConsumeCreditReservationRequest.builder()
                                    .reservationReference(resumeOp.getReservationReference())
                                    .consumptionAmount(resumeOp.getCreditsRequired())
                                    .businessOperationReference(resumeOp.getOperationReference())
                                    .consumptionNotes("Auto-repaired unconsumed reservation for completed resume operation " + resumeOp.getOperationReference())
                                    .idempotencyKey("AUTO-CONS-RES-" + resumeOp.getOperationReference())
                                    .build(),
                            authentication
                    );
                    resumeOp.setCreditsConsumed(cons.getConsumedCreditAmount());
                    resumeOp.setConsumptionLedgerTxRef(cons.getConsumptionLedgerTxReference());
                    resumeOp.setBillingStatus(ResumeCreditBillingStatus.CREDITS_CONSUMED);
                    resumeOperationRepository.save(resumeOp);

                    finding.setResolutionStatus(CreditReconciliationFindingStatus.AUTO_REPAIRED);
                    finding.setCorrectiveActionTaken("CONSUMED_PENDING_RESUME_RESERVATION");
                    finding.setCorrectiveTxReference(cons.getConsumptionLedgerTxReference());
                    finding.setResolvedAt(LocalDateTime.now());
                    finding = reconciliationFindingRepository.save(finding);
                } catch (Exception ex) {
                    finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED);
                    finding = reconciliationFindingRepository.save(finding);
                }
            }
            runFindings.add(finding);
        }

        // 3. Failed/cancelled CREDIT_PAID resume operation where credits were consumed but not reversed
        if (resumeOp.getBillingMode() == ResumeOperationBillingMode.CREDIT_PAID
                && (resumeOp.getOperationStatus() == ResumeCreditOperationStatus.FAILED
                || resumeOp.getOperationStatus() == ResumeCreditOperationStatus.CANCELLED)
                && resumeOp.getCreditsConsumed() != null
                && resumeOp.getCreditsConsumed().compareTo(BigDecimal.ZERO) > 0
                && resumeOp.getReversalLedgerTxRef() == null
                && resumeOp.getConsumptionLedgerTxRef() != null) {
            String discKey = "RESUME_FAILED_WITH_CONSUMPTION:" + resumeOp.getOperationReference();
            HirrCreditReconciliationFindingEntity finding = recordOrUpdateFinding(
                    run, discKey, CreditReconciliationCategory.RESUME_PROCESSING_INCONSISTENCY,
                    "RESUME_CONSUMPTION_WITHOUT_OPERATION", "HIGH",
                    CreditRedemptionWorkflowType.RESUME_INTELLIGENCE,
                    resumeOp.getAccountPositionId(), resumeOp.getWalletReference(), resumeOp.getCompanyId(), resumeOp.getOwnerUserId(),
                    resumeOp.getOperationReference(), resumeOp.getReservationReference(), resumeOp.getConsumptionLedgerTxRef(),
                    "RESUME_DOCUMENT", resumeOp.getDocumentId(),
                    BigDecimal.ZERO, resumeOp.getCreditsConsumed(), resumeOp.getCreditsConsumed(),
                    "Failed resume operation " + resumeOp.getOperationReference() + " consumed credits without compensating reversal",
                    "operationRef=" + resumeOp.getOperationReference() + ", consumptionTxRef=" + resumeOp.getConsumptionLedgerTxRef(),
                    CreditReconciliationFindingStatus.OPEN
            );
            if (autoRepair && finding.getResolutionStatus() == CreditReconciliationFindingStatus.OPEN) {
                try {
                    CreditTransactionReversalDto rev = reservationService.reverseTransaction(
                            ReverseCreditTransactionRequest.builder()
                                    .originalTransactionReference(resumeOp.getConsumptionLedgerTxRef())
                                    .reversalReasonType(CreditReversalReasonType.ENTITLEMENT_PROVISIONING_FAILURE)
                                    .reversalReasonNotes("Auto-repaired compensating reversal for failed resume operation " + resumeOp.getOperationReference())
                                    .idempotencyKey("AUTO-REV-RES-" + resumeOp.getOperationReference())
                                    .build(),
                            authentication
                    );
                    resumeOp.setReversalLedgerTxRef(rev.getCompensatingTransactionReference());
                    resumeOp.setBillingStatus(ResumeCreditBillingStatus.CREDITS_REVERSED);
                    resumeOperationRepository.save(resumeOp);

                    finding.setResolutionStatus(CreditReconciliationFindingStatus.AUTO_REPAIRED);
                    finding.setCorrectiveActionTaken("COMPENSATING_REVERSAL_FOR_FAILED_RESUME_OP");
                    finding.setCorrectiveTxReference(rev.getCompensatingTransactionReference());
                    finding.setResolvedAt(LocalDateTime.now());
                    finding = reconciliationFindingRepository.save(finding);
                } catch (Exception ex) {
                    finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED);
                    finding = reconciliationFindingRepository.save(finding);
                }
            }
            runFindings.add(finding);
        }
    }

    private void scanRecruitmentRedemptionConsistency(
            HirrCreditReconciliationRunEntity run,
            HirrCreditRecruitmentFeatureRedemptionEntity recRed,
            int staleMinutes,
            boolean autoRepair,
            Authentication authentication,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        // 1. Cross-tenant job or campaign mismatch
        if (recRed.getTargetJobId() != null && recRed.getCompanyId() != null) {
            Optional<JobPosting> jobOpt = jobPostingRepository.findById(recRed.getTargetJobId());
            if (jobOpt.isPresent() && !Objects.equals(jobOpt.get().getCompanyId(), recRed.getCompanyId())) {
                String discKey = "REC_CROSS_TENANT_JOB:" + recRed.getRedemptionReference();
                runFindings.add(recordOrUpdateFinding(
                        run, discKey, CreditReconciliationCategory.CAMPAIGN_AND_FEATURED_LISTING_INCONSISTENCY,
                        "CROSS_TENANT_RECRUITMENT_REDEMPTION_MISMATCH", "CRITICAL",
                        CreditRedemptionWorkflowType.RECRUITMENT_FEATURE,
                        recRed.getAccountPositionId(), recRed.getWalletReference(), recRed.getCompanyId(), recRed.getOwnerUserId(),
                        recRed.getRedemptionReference(), recRed.getReservationReference(), recRed.getConsumptionLedgerTxRef(),
                        "JOB_POSTING", recRed.getTargetJobId(),
                        recRed.getCreditsRequired(), recRed.getCreditsConsumed(), BigDecimal.ZERO,
                        "Recruitment redemption " + recRed.getRedemptionReference() + " companyId (" + recRed.getCompanyId()
                                + ") does not match target JobPosting companyId (" + jobOpt.get().getCompanyId() + ")",
                        "redemptionRef=" + recRed.getRedemptionReference() + ", targetJobId=" + recRed.getTargetJobId(),
                        CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                ));
            }
        }

        // 2. Failed or rolled-back activation with held RESERVED reservation
        if ((recRed.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.FAILED
                || recRed.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.CANCELLED
                || recRed.getActivationStatus() == RecruitmentFeatureActivationStatus.FAILED
                || recRed.getActivationStatus() == RecruitmentFeatureActivationStatus.ROLLED_BACK)
                && recRed.getReservationReference() != null) {
            Optional<HirrCreditReservationEntity> resOpt = reservationRepository
                    .findByReservationReference(recRed.getReservationReference());
            if (resOpt.isPresent() && resOpt.get().getReservationState() == CreditReservationState.RESERVED) {
                String discKey = "REC_FAILED_HELD_RES:" + recRed.getRedemptionReference();
                HirrCreditReconciliationFindingEntity finding = recordOrUpdateFinding(
                        run, discKey, CreditReconciliationCategory.CAMPAIGN_AND_FEATURED_LISTING_INCONSISTENCY,
                        "FAILED_ACTIVATION_WITH_HELD_RESERVATION", "HIGH",
                        CreditRedemptionWorkflowType.RECRUITMENT_FEATURE,
                        recRed.getAccountPositionId(), recRed.getWalletReference(), recRed.getCompanyId(), recRed.getOwnerUserId(),
                        recRed.getRedemptionReference(), recRed.getReservationReference(), null,
                        "JOB_POSTING", recRed.getTargetJobId(),
                        BigDecimal.ZERO, resOpt.get().getReservedCreditAmount(), resOpt.get().getReservedCreditAmount(),
                        "Failed recruitment feature redemption " + recRed.getRedemptionReference()
                                + " left reservation " + recRed.getReservationReference() + " in RESERVED state",
                        "redemptionRef=" + recRed.getRedemptionReference() + ", reservationRef=" + recRed.getReservationReference(),
                        CreditReconciliationFindingStatus.OPEN
                );
                if (autoRepair && finding.getResolutionStatus() == CreditReconciliationFindingStatus.OPEN) {
                    try {
                        CreditReservationReleaseResultDto rel = reservationService.releaseReservation(
                                ReleaseCreditReservationRequest.builder()
                                        .reservationReference(recRed.getReservationReference())
                                        .releaseReason("Auto-repaired held reservation for failed recruitment activation " + recRed.getRedemptionReference())
                                        .idempotencyKey("AUTO-REL-REC-" + recRed.getRedemptionReference())
                                        .build(),
                                authentication
                        );
                        recRed.setReconciliationRequired(false);
                        recruitmentRedemptionRepository.save(recRed);
                        finding.setResolutionStatus(CreditReconciliationFindingStatus.AUTO_REPAIRED);
                        finding.setCorrectiveActionTaken("RELEASED_HELD_RESERVATION");
                        finding.setCorrectiveTxReference(rel.getReleaseLedgerTxReference());
                        finding.setResolvedAt(LocalDateTime.now());
                        finding = reconciliationFindingRepository.save(finding);
                    } catch (Exception ex) {
                        finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED);
                        finding = reconciliationFindingRepository.save(finding);
                    }
                }
                runFindings.add(finding);
            }
        }

        // 3. Credits consumed without active feature and without compensating reversal
        if (recRed.getBillingMode() == RecruitmentFeatureBillingMode.CREDIT_PAID
                && recRed.getCreditsConsumed() != null
                && recRed.getCreditsConsumed().compareTo(BigDecimal.ZERO) > 0
                && (recRed.getActivationStatus() == RecruitmentFeatureActivationStatus.FAILED
                || recRed.getActivationStatus() == RecruitmentFeatureActivationStatus.ROLLED_BACK)
                && recRed.getReversalLedgerTxRef() == null
                && recRed.getConsumptionLedgerTxRef() != null) {
            String discKey = "REC_CONSUMED_NO_ACTIVATION:" + recRed.getRedemptionReference();
            HirrCreditReconciliationFindingEntity finding = recordOrUpdateFinding(
                    run, discKey, CreditReconciliationCategory.CAMPAIGN_AND_FEATURED_LISTING_INCONSISTENCY,
                    "RECRUITMENT_CONSUMPTION_WITHOUT_ACTIVATION", "CRITICAL",
                    CreditRedemptionWorkflowType.RECRUITMENT_FEATURE,
                    recRed.getAccountPositionId(), recRed.getWalletReference(), recRed.getCompanyId(), recRed.getOwnerUserId(),
                    recRed.getRedemptionReference(), recRed.getReservationReference(), recRed.getConsumptionLedgerTxRef(),
                    "JOB_POSTING", recRed.getTargetJobId(),
                    BigDecimal.ZERO, recRed.getCreditsConsumed(), recRed.getCreditsConsumed(),
                    "Recruitment redemption " + recRed.getRedemptionReference() + " consumed " + recRed.getCreditsConsumed()
                            + " credits but feature activation Status is " + recRed.getActivationStatus(),
                    "redemptionRef=" + recRed.getRedemptionReference() + ", consumptionTxRef=" + recRed.getConsumptionLedgerTxRef(),
                    CreditReconciliationFindingStatus.OPEN
            );
            if (autoRepair && finding.getResolutionStatus() == CreditReconciliationFindingStatus.OPEN) {
                try {
                    CreditTransactionReversalDto rev = reservationService.reverseTransaction(
                            ReverseCreditTransactionRequest.builder()
                                    .originalTransactionReference(recRed.getConsumptionLedgerTxRef())
                                    .reversalReasonType(CreditReversalReasonType.ENTITLEMENT_PROVISIONING_FAILURE)
                                    .reversalReasonNotes("Auto-repaired compensating reversal for unactivated recruitment feature " + recRed.getRedemptionReference())
                                    .idempotencyKey("AUTO-REV-REC-" + recRed.getRedemptionReference())
                                    .build(),
                            authentication
                    );
                    recRed.setReversalLedgerTxRef(rev.getCompensatingTransactionReference());
                    recRed.setReconciliationRequired(false);
                    recruitmentRedemptionRepository.save(recRed);
                    finding.setResolutionStatus(CreditReconciliationFindingStatus.AUTO_REPAIRED);
                    finding.setCorrectiveActionTaken("COMPENSATING_REVERSAL_ISSUED");
                    finding.setCorrectiveTxReference(rev.getCompensatingTransactionReference());
                    finding.setResolvedAt(LocalDateTime.now());
                    finding = reconciliationFindingRepository.save(finding);
                } catch (Exception ex) {
                    finding.setResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED);
                    finding = reconciliationFindingRepository.save(finding);
                }
            }
            runFindings.add(finding);
        }
    }

    private void scanJobPromotionsWithoutAuthorizedRedemption(
            HirrCreditReconciliationRunEntity run,
            ExecuteCreditReconciliationRequest req,
            int batchLimit,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        List<JobPromotion> promotions = jobPromotionRepository.findAll(PageRequest.of(0, batchLimit)).getContent();
        for (JobPromotion promo : promotions) {
            if (promo.getStatus() == JobPromotionStatus.ACTIVE
                    && "CREDIT_PAID".equalsIgnoreCase(promo.getBillingMode())) {
                String redRef = promo.getCreditRedemptionReference();
                Optional<HirrCreditRecruitmentFeatureRedemptionEntity> redOpt = (redRef != null && !redRef.isBlank())
                        ? recruitmentRedemptionRepository.findByRedemptionReference(redRef)
                        : Optional.empty();
                if (redOpt.isEmpty()
                        || redOpt.get().getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.FAILED
                        || redOpt.get().getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.CANCELLED) {
                    String discKey = "PROMO_ACTIVE_NO_REDEMPTION:" + promo.getId();
                    runFindings.add(recordOrUpdateFinding(
                            run, discKey, CreditReconciliationCategory.CAMPAIGN_AND_FEATURED_LISTING_INCONSISTENCY,
                            "ACTIVE_PROMOTION_WITHOUT_REDEMPTION_EVIDENCE", "CRITICAL",
                            CreditRedemptionWorkflowType.RECRUITMENT_FEATURE,
                            null, null, promo.getCompanyId(), promo.getUserId(),
                            redRef, promo.getCreditReservationReference(), promo.getCreditConsumptionTxRef(),
                            "JOB_PROMOTION", promo.getId(),
                            BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                            "Active credit-paid JobPromotion #" + promo.getId() + " has missing or failed credit redemption record (" + redRef + ")",
                            "promotionId=" + promo.getId() + ", jobId=" + promo.getJobId() + ", creditRedemptionRef=" + redRef,
                            CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                    ));
                }
            }
        }
    }

    private void scanRewardAndLedgerConsistency(
            HirrCreditReconciliationRunEntity run,
            ExecuteCreditReconciliationRequest req,
            int batchLimit,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        if (creditAwardRecordRepository == null) return;
        List<ReferralCreditAwardRecordEntity> awards = Collections.emptyList();
        if (req.getCompanyId() != null) {
            List<ReferralCreditAwardRecordEntity> found = creditAwardRecordRepository.findByCompanyIdOrderByCreatedAtDesc(req.getCompanyId());
            if (found != null) awards = found;
        } else if (req.getOwnerUserId() != null) {
            List<ReferralCreditAwardRecordEntity> found = creditAwardRecordRepository.findByReferrerUserIdOrderByCreatedAtDesc(req.getOwnerUserId());
            if (found != null) awards = found;
        } else {
            Page<ReferralCreditAwardRecordEntity> page = creditAwardRecordRepository.findAll(PageRequest.of(0, Math.min(batchLimit, 1000)));
            if (page != null && page.getContent() != null) {
                awards = page.getContent();
            }
        }

        Map<String, List<ReferralCreditAwardRecordEntity>> awardsBySubmissionAndMilestone = new HashMap<>();

        for (ReferralCreditAwardRecordEntity award : awards) {
            if (award.getReferralSubmissionId() != null && award.getQualifyingMilestone() != null
                    && award.getLifecycleState() != CreditRewardLifecycleState.CANCELLED
                    && award.getLifecycleState() != CreditRewardLifecycleState.REVERSED) {
                String subKey = award.getReferralSubmissionId() + ":" + award.getQualifyingMilestone();
                awardsBySubmissionAndMilestone.computeIfAbsent(subKey, k -> new ArrayList<>()).add(award);
            }

            String txRef = award.getLedgerTransactionReference();
            if (award.getLifecycleState() == CreditRewardLifecycleState.AVAILABLE
                    || award.getLifecycleState() == CreditRewardLifecycleState.APPROVED
                    || award.getLifecycleState() == CreditRewardLifecycleState.PENDING) {
                if (txRef == null || txRef.isBlank()) {
                    String discKey = "AWARD_MISSING_LEDGER_TX:" + award.getCreditAwardReference();
                    runFindings.add(recordOrUpdateFinding(
                            run, discKey, CreditReconciliationCategory.REWARD_AND_LEDGER,
                            "REWARD_LEDGER_RECORD_MISSING", "CRITICAL",
                            null,
                            award.getAccountPositionId(), null, award.getCompanyId(), award.getReferrerUserId(),
                            award.getCreditAwardReference(), null, null,
                            "REFERRAL_CREDIT_AWARD", award.getId(),
                            award.getCreditQuantity(), BigDecimal.ZERO, award.getCreditQuantity(),
                            "Credit award " + award.getCreditAwardReference() + " has no linked ledger transaction reference",
                            "awardRef=" + award.getCreditAwardReference() + ", state=" + award.getLifecycleState(),
                            CreditReconciliationFindingStatus.OPEN
                    ));
                } else {
                    Optional<HirrCreditLedgerTransactionEntity> txOpt = ledgerTransactionRepository.findByTransactionReference(txRef);
                    if (txOpt.isEmpty()) {
                        String discKey = "AWARD_NONEXISTENT_LEDGER_TX:" + award.getCreditAwardReference() + ":" + txRef;
                        runFindings.add(recordOrUpdateFinding(
                                run, discKey, CreditReconciliationCategory.REWARD_AND_LEDGER,
                                "REWARD_LEDGER_RECORD_MISSING", "CRITICAL",
                                null,
                                award.getAccountPositionId(), null, award.getCompanyId(), award.getReferrerUserId(),
                                award.getCreditAwardReference(), null, txRef,
                                "REFERRAL_CREDIT_AWARD", award.getId(),
                                award.getCreditQuantity(), BigDecimal.ZERO, award.getCreditQuantity(),
                                "Credit award " + award.getCreditAwardReference() + " references non-existent ledger tx " + txRef,
                                "awardRef=" + award.getCreditAwardReference() + ", missingTx=" + txRef,
                                CreditReconciliationFindingStatus.OPEN
                        ));
                    } else {
                        HirrCreditLedgerTransactionEntity tx = txOpt.get();
                        BigDecimal awardQty = award.getCreditQuantity() != null ? award.getCreditQuantity().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
                        BigDecimal txQty = tx.getCreditQuantity() != null ? tx.getCreditQuantity().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
                        if (awardQty.compareTo(txQty) != 0) {
                            String discKey = "AWARD_LEDGER_AMOUNT_MISMATCH:" + award.getCreditAwardReference();
                            runFindings.add(recordOrUpdateFinding(
                                    run, discKey, CreditReconciliationCategory.REWARD_AND_LEDGER,
                                    "AWARD_LEDGER_AMOUNT_MISMATCH", "HIGH",
                                    null,
                                    award.getAccountPositionId(), null, award.getCompanyId(), award.getReferrerUserId(),
                                    award.getCreditAwardReference(), null, txRef,
                                    "REFERRAL_CREDIT_AWARD", award.getId(),
                                    awardQty, txQty, txQty.subtract(awardQty),
                                    "Award credit quantity (" + awardQty + ") does not match ledger transaction quantity (" + txQty + ")",
                                    "awardRef=" + award.getCreditAwardReference() + ", txRef=" + txRef,
                                    CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                            ));
                        }
                    }
                }
            }
        }

        for (Map.Entry<String, List<ReferralCreditAwardRecordEntity>> entry : awardsBySubmissionAndMilestone.entrySet()) {
            if (entry.getValue().size() > 1) {
                ReferralCreditAwardRecordEntity duplicateAward = entry.getValue().get(1);
                String discKey = "DUPLICATE_REWARD_ISSUANCE:" + entry.getKey();
                runFindings.add(recordOrUpdateFinding(
                        run, discKey, CreditReconciliationCategory.REWARD_AND_LEDGER,
                        "DUPLICATE_REWARD_ISSUANCE", "CRITICAL",
                        null,
                        duplicateAward.getAccountPositionId(), null, duplicateAward.getCompanyId(), duplicateAward.getReferrerUserId(),
                        duplicateAward.getCreditAwardReference(), null, duplicateAward.getLedgerTransactionReference(),
                        "REFERRAL_CREDIT_AWARD", duplicateAward.getId(),
                        BigDecimal.ZERO, duplicateAward.getCreditQuantity(), duplicateAward.getCreditQuantity(),
                        "Multiple active awards detected for referral submission milestone " + entry.getKey() + ": " + entry.getValue().size() + " active awards",
                        "submissionMilestone=" + entry.getKey() + ", duplicateCount=" + entry.getValue().size(),
                        CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                ));
            }
        }
    }

    private void scanRefundAndReversalConsistency(
            HirrCreditReconciliationRunEntity run,
            ExecuteCreditReconciliationRequest req,
            int batchLimit,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        if (ledgerTransactionRepository == null) return;
        List<HirrCreditLedgerTransactionEntity> reversals = Collections.emptyList();
        if (req.getCompanyId() != null) {
            List<HirrCreditLedgerTransactionEntity> found = ledgerTransactionRepository.findByCompanyIdOrderByCreatedAtDesc(req.getCompanyId());
            if (found != null) reversals = found;
        } else {
            Page<HirrCreditLedgerTransactionEntity> page = ledgerTransactionRepository.findByTransactionTypeOrderByCreatedAtDesc(
                    HirrCreditTransactionType.REWARD_REVERSAL, PageRequest.of(0, Math.min(batchLimit, 1000)));
            if (page != null && page.getContent() != null) {
                reversals = page.getContent();
            }
        }

        for (HirrCreditLedgerTransactionEntity rev : reversals) {
            if (rev.getTransactionType() != HirrCreditTransactionType.REWARD_REVERSAL) continue;
            String origTxRef = rev.getRelatedTransactionReference();
            if (origTxRef == null || origTxRef.isBlank()) {
                origTxRef = rev.getReason();
            }
            if (origTxRef != null && origTxRef.contains("CTX-")) {
                int start = origTxRef.indexOf("CTX-");
                int end = origTxRef.indexOf(" ", start);
                origTxRef = (end != -1) ? origTxRef.substring(start, end).trim() : origTxRef.substring(start).trim();
            }

            if (origTxRef != null && origTxRef.startsWith("CTX-")) {
                Optional<HirrCreditLedgerTransactionEntity> origOpt = ledgerTransactionRepository.findByTransactionReference(origTxRef);
                if (origOpt.isEmpty()) {
                    String discKey = "ORPHAN_CREDIT_REVERSAL:" + rev.getTransactionReference() + ":" + origTxRef;
                    runFindings.add(recordOrUpdateFinding(
                            run, discKey, CreditReconciliationCategory.REFUND_AND_REVERSAL,
                            "ORPHAN_CREDIT_REVERSAL", "CRITICAL",
                            null,
                            rev.getAccountPositionId(), null, rev.getCompanyId(), rev.getOwnerUserId(),
                            null, null, rev.getTransactionReference(),
                            "LEDGER_TRANSACTION", rev.getId(),
                            BigDecimal.ZERO, rev.getCreditQuantity(), rev.getCreditQuantity(),
                            "Credit reversal " + rev.getTransactionReference() + " references non-existent original transaction " + origTxRef,
                            "reversalRef=" + rev.getTransactionReference() + ", missingOrigRef=" + origTxRef,
                            CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                    ));
                } else {
                    HirrCreditLedgerTransactionEntity origTx = origOpt.get();
                    if (rev.getCreditQuantity().compareTo(origTx.getCreditQuantity()) > 0) {
                        String discKey = "REVERSAL_EXCEEDS_ORIGINAL:" + rev.getTransactionReference();
                        runFindings.add(recordOrUpdateFinding(
                                run, discKey, CreditReconciliationCategory.REFUND_AND_REVERSAL,
                                "REVERSAL_EXCEEDS_ORIGINAL_AMOUNT", "CRITICAL",
                                null,
                                rev.getAccountPositionId(), null, rev.getCompanyId(), rev.getOwnerUserId(),
                                null, null, rev.getTransactionReference(),
                                "LEDGER_TRANSACTION", rev.getId(),
                                origTx.getCreditQuantity(), rev.getCreditQuantity(), rev.getCreditQuantity().subtract(origTx.getCreditQuantity()),
                                "Credit reversal amount (" + rev.getCreditQuantity() + ") exceeds original transaction amount (" + origTx.getCreditQuantity() + ")",
                                "reversalRef=" + rev.getTransactionReference() + ", origRef=" + origTxRef,
                                CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                        ));
                    }
                }
            }
        }
    }

    private void scanOutboxConsistency(
            HirrCreditReconciliationRunEntity run,
            int staleMinutes,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        if (outboxEventRepository == null) return;
        Page<OutboxEvent> page = outboxEventRepository.findByStatusOrderByCreatedAtDesc(
                OutboxStatus.FAILED, PageRequest.of(0, 100));
        if (page == null || page.getContent() == null) return;
        List<OutboxEvent> failedEvents = page.getContent();

        for (OutboxEvent event : failedEvents) {
            String eventTypeStr = event.getEventType() != null ? event.getEventType().name() : "";
            if (eventTypeStr.toLowerCase().contains("referral") || eventTypeStr.toLowerCase().contains("credit")) {
                String discKey = "OUTBOX_FAILED_EVENT:" + event.getId();
                runFindings.add(recordOrUpdateFinding(
                        run, discKey, CreditReconciliationCategory.OUTBOX_AND_EVENT,
                        "FAILED_OUTBOX_EVENT", "HIGH",
                        null,
                        null, null, null, null,
                        event.getCorrelationId(), null, null,
                        "OUTBOX_EVENT", event.getId(),
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        "Referral/Credit transactional outbox event #" + event.getId() + " is in FAILED state: " + event.getFailureReason(),
                        "eventId=" + event.getId() + ", eventType=" + eventTypeStr + ", error=" + event.getFailureReason(),
                        CreditReconciliationFindingStatus.OPEN
                ));
            }
        }
    }

    private void scanAdministrativeDualControlConsistency(
            HirrCreditReconciliationRunEntity run,
            ExecuteCreditReconciliationRequest req,
            int batchLimit,
            List<HirrCreditReconciliationFindingEntity> runFindings
    ) {
        if (approvalRequestRepository == null || ledgerTransactionRepository == null) return;
        Page<HirrCreditLedgerTransactionEntity> page = ledgerTransactionRepository
                .findByTransactionTypeOrderByCreatedAtDesc(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT, PageRequest.of(0, Math.min(batchLimit, 1000)));
        if (page == null || page.getContent() == null) return;
        List<HirrCreditLedgerTransactionEntity> adminTxs = page.getContent();

        for (HirrCreditLedgerTransactionEntity adminTx : adminTxs) {
            String approvalRef = adminTx.getRelatedTransactionReference();
            if (approvalRef == null || approvalRef.isBlank()) {
                approvalRef = adminTx.getSourceEventReference();
            }
            if (approvalRef != null && approvalRef.startsWith("PA-")) {
                Optional<PrivilegedActionApprovalRequestEntity> reqOpt = approvalRequestRepository.findByRequestReference(approvalRef);
                if (reqOpt.isEmpty() || reqOpt.get().getStatus() != ApprovalRequestStatus.APPROVED) {
                    String discKey = "UNAUTHORIZED_ADMIN_ADJUSTMENT:" + adminTx.getTransactionReference();
                    runFindings.add(recordOrUpdateFinding(
                            run, discKey, CreditReconciliationCategory.ADMINISTRATIVE_ADJUSTMENT,
                            "UNAUTHORIZED_ADMIN_ADJUSTMENT", "CRITICAL",
                            null,
                            adminTx.getAccountPositionId(), null, adminTx.getCompanyId(), adminTx.getOwnerUserId(),
                            null, null, adminTx.getTransactionReference(),
                            "LEDGER_TRANSACTION", adminTx.getId(),
                            BigDecimal.ZERO, adminTx.getCreditQuantity(), adminTx.getCreditQuantity(),
                            "Administrative credit adjustment " + adminTx.getTransactionReference() + " lacks valid APPROVED dual-control governance approval (" + approvalRef + ")",
                            "txRef=" + adminTx.getTransactionReference() + ", approvalRef=" + approvalRef,
                            CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
                    ));
                }
            }
        }
    }

    private HirrCreditReconciliationFindingEntity recordOrUpdateFinding(
            HirrCreditReconciliationRunEntity run,
            String discrepancyKey,
            CreditReconciliationCategory category,
            String discrepancyType,
            String severity,
            CreditRedemptionWorkflowType workflowType,
            Long accountPositionId,
            String walletReference,
            Long companyId,
            Long ownerUserId,
            String operationReference,
            String reservationReference,
            String ledgerTxReference,
            String businessResourceType,
            Long businessResourceId,
            BigDecimal expectedCredits,
            BigDecimal actualCredits,
            BigDecimal discrepancyDelta,
            String description,
            String evidenceSummary,
            CreditReconciliationFindingStatus initialStatus
    ) {
        Optional<HirrCreditReconciliationFindingEntity> existingOpt =
                reconciliationFindingRepository.findByDiscrepancyKey(discrepancyKey);
        if (existingOpt.isPresent()) {
            return existingOpt.get();
        }
        HirrCreditReconciliationFindingEntity finding = HirrCreditReconciliationFindingEntity.builder()
                .findingReference("CFIND-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase())
                .runId(run.getId())
                .runReference(run.getRunReference())
                .discrepancyKey(discrepancyKey)
                .category(category)
                .discrepancyType(discrepancyType)
                .severity(severity)
                .workflowType(workflowType)
                .accountPositionId(accountPositionId)
                .walletReference(walletReference)
                .companyId(companyId)
                .ownerUserId(ownerUserId)
                .operationReference(operationReference)
                .reservationReference(reservationReference)
                .ledgerTxReference(ledgerTxReference)
                .businessResourceType(businessResourceType)
                .businessResourceId(businessResourceId)
                .expectedCredits(expectedCredits)
                .actualCredits(actualCredits)
                .creditDiscrepancyDelta(discrepancyDelta)
                .resolutionStatus(initialStatus)
                .description(description)
                .evidenceSummary(evidenceSummary)
                .build();
        return reconciliationFindingRepository.save(finding);
    }

    private void synchronizeWalletPositionWithAuthoritativeLedgerAndReservations(
            HirrCreditAccountPositionEntity wallet
    ) {
        Page<HirrCreditReservationEntity> walletResPage = reservationRepository
                .findByAccountPositionIdOrderByCreatedAtDesc(wallet.getId(), PageRequest.of(0, 500));
        BigDecimal activeReservedSum = walletResPage.getContent().stream()
                .filter(r -> r.getReservationState() == CreditReservationState.RESERVED)
                .map(HirrCreditReservationEntity::getRemainingReservedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        List<HirrCreditLedgerTransactionEntity> txs = ledgerTransactionRepository
                .findByAccountPositionIdOrderByCreatedAtDesc(wallet.getId());
        if (!txs.isEmpty()) {
            HirrCreditLedgerTransactionEntity latestTx = txs.get(0);
            wallet.setAvailableCredits(latestTx.getAvailableAfter().setScale(2, RoundingMode.HALF_UP));
            wallet.setPendingCredits(latestTx.getPendingAfter().setScale(2, RoundingMode.HALF_UP));
            wallet.setLastTransactionReference(latestTx.getTransactionReference());
        }
        wallet.setReservedCredits(activeReservedSum);
        accountPositionRepository.save(wallet);
    }

    // =========================================================================
    // STATE MAPPING & RESOLUTION HELPERS
    // =========================================================================

    private CreditRedemptionRecoveryState mapSubscriptionState(HirrCreditSubscriptionRedemptionEntity sub) {
        if (sub.getRedemptionStatus() == null) return CreditRedemptionRecoveryState.REQUESTED;
        return switch (sub.getRedemptionStatus()) {
            case REQUESTED, VALIDATING -> CreditRedemptionRecoveryState.REQUESTED;
            case CREDITS_RESERVED -> CreditRedemptionRecoveryState.CREDITS_RESERVED;
            case ACTIVATION_PENDING -> CreditRedemptionRecoveryState.BUSINESS_ACTION_PENDING;
            case COMPLETED -> sub.getConsumptionTxReference() != null
                    ? CreditRedemptionRecoveryState.CREDITS_CONSUMED
                    : CreditRedemptionRecoveryState.BUSINESS_ACTION_COMPLETED;
            case COMPENSATION_PENDING -> CreditRedemptionRecoveryState.COMPENSATION_PENDING;
            case COMPENSATED, CANCELLED -> CreditRedemptionRecoveryState.RECONCILED;
            case FAILED -> CreditRedemptionRecoveryState.FAILED;
        };
    }

    private CreditRedemptionRecoveryState mapAddonState(HirrCreditAddonRedemptionEntity addon) {
        if (addon.getRedemptionStatus() == null) return CreditRedemptionRecoveryState.REQUESTED;
        return switch (addon.getRedemptionStatus()) {
            case REQUESTED, VALIDATING -> CreditRedemptionRecoveryState.REQUESTED;
            case CREDITS_RESERVED -> CreditRedemptionRecoveryState.CREDITS_RESERVED;
            case ACTIVATION_PENDING -> CreditRedemptionRecoveryState.BUSINESS_ACTION_PENDING;
            case COMPLETED -> addon.getConsumptionTxReference() != null
                    ? CreditRedemptionRecoveryState.CREDITS_CONSUMED
                    : CreditRedemptionRecoveryState.BUSINESS_ACTION_COMPLETED;
            case COMPENSATION_PENDING -> CreditRedemptionRecoveryState.COMPENSATION_PENDING;
            case COMPENSATED, CANCELLED -> CreditRedemptionRecoveryState.RECONCILED;
            case FAILED -> CreditRedemptionRecoveryState.FAILED;
        };
    }

    private CreditRedemptionRecoveryState mapResumeState(HirrCreditResumeOperationEntity resume) {
        if (resume.getOperationStatus() == ResumeCreditOperationStatus.RECONCILIATION_REQUIRED
                || Boolean.TRUE.equals(resume.getReconciliationRequired())) {
            return CreditRedemptionRecoveryState.RETRY_PENDING;
        }
        if (resume.getOperationStatus() == ResumeCreditOperationStatus.COMPLETED) {
            if (resume.getBillingMode() == ResumeOperationBillingMode.CREDIT_PAID
                    && resume.getConsumptionLedgerTxRef() == null) {
                return CreditRedemptionRecoveryState.BUSINESS_ACTION_COMPLETED;
            }
            return CreditRedemptionRecoveryState.CREDITS_CONSUMED;
        }
        if (resume.getOperationStatus() == ResumeCreditOperationStatus.PROCESSING) {
            return CreditRedemptionRecoveryState.BUSINESS_ACTION_PENDING;
        }
        if (resume.getOperationStatus() == ResumeCreditOperationStatus.FAILED
                || resume.getOperationStatus() == ResumeCreditOperationStatus.CANCELLED) {
            if (resume.getBillingStatus() == ResumeCreditBillingStatus.CREDITS_RESERVED) {
                return CreditRedemptionRecoveryState.RELEASE_PENDING;
            }
            return CreditRedemptionRecoveryState.RECONCILED;
        }
        return CreditRedemptionRecoveryState.REQUESTED;
    }

    private CreditRedemptionRecoveryState mapRecruitmentState(HirrCreditRecruitmentFeatureRedemptionEntity rec) {
        if (Boolean.TRUE.equals(rec.getReconciliationRequired())) {
            return CreditRedemptionRecoveryState.RETRY_PENDING;
        }
        if (rec.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.COMPLETED) {
            if (rec.getBillingMode() == RecruitmentFeatureBillingMode.CREDIT_PAID
                    && rec.getConsumptionLedgerTxRef() == null) {
                return CreditRedemptionRecoveryState.BUSINESS_ACTION_COMPLETED;
            }
            return CreditRedemptionRecoveryState.CREDITS_CONSUMED;
        }
        if (rec.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.CREDITS_RESERVED) {
            return CreditRedemptionRecoveryState.CREDITS_RESERVED;
        }
        if (rec.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.ACTIVATION_PENDING) {
            return CreditRedemptionRecoveryState.BUSINESS_ACTION_PENDING;
        }
        if (rec.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.CANCELLED) {
            return CreditRedemptionRecoveryState.RECONCILED;
        }
        if (rec.getRedemptionStatus() == RecruitmentFeatureRedemptionStatus.FAILED) {
            return CreditRedemptionRecoveryState.FAILED;
        }
        return CreditRedemptionRecoveryState.REQUESTED;
    }

    private boolean isRedemptionWorkflowReference(String ref) {
        return CreditRedemptionWorkflowType.fromOperationReference(ref) != null;
    }

    private boolean doesRedemptionOperationExist(String opRef) {
        CreditRedemptionWorkflowType wf = CreditRedemptionWorkflowType.fromOperationReference(opRef);
        if (wf == null) return true;
        return switch (wf) {
            case SUBSCRIPTION_REDEMPTION -> subscriptionRedemptionRepository.findByRedemptionReference(opRef).isPresent();
            case ADDON_REDEMPTION -> addonRedemptionRepository.findByRedemptionReference(opRef).isPresent();
            case RESUME_INTELLIGENCE -> resumeOperationRepository.findByOperationReference(opRef).isPresent();
            case RECRUITMENT_FEATURE -> recruitmentRedemptionRepository.findByRedemptionReference(opRef).isPresent();
        };
    }

    private List<HirrCreditAccountPositionEntity> resolveTargetWallets(
            ExecuteCreditReconciliationRequest req,
            int batchLimit
    ) {
        if (req.getAccountPositionId() != null) {
            return accountPositionRepository.findById(req.getAccountPositionId())
                    .map(List::of)
                    .orElse(Collections.emptyList());
        }
        if (req.getWalletReference() != null && !req.getWalletReference().isBlank()) {
            return accountPositionRepository.findByAccountReference(req.getWalletReference().trim())
                    .map(List::of)
                    .orElse(Collections.emptyList());
        }
        if (req.getCompanyId() != null) {
            return accountPositionRepository.findByAccountTypeAndCompanyId(
                            HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, req.getCompanyId())
                    .map(List::of)
                    .orElse(Collections.emptyList());
        }
        if (req.getOwnerUserId() != null) {
            return accountPositionRepository.findByAccountTypeAndOwnerUserId(
                            HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, req.getOwnerUserId())
                    .map(List::of)
                    .orElse(Collections.emptyList());
        }
        return accountPositionRepository.findAll(PageRequest.of(0, batchLimit)).getContent();
    }

    private List<HirrCreditReservationEntity> resolveTargetReservations(
            ExecuteCreditReconciliationRequest req,
            List<HirrCreditAccountPositionEntity> wallets,
            int batchLimit
    ) {
        if (req.getCompanyId() != null) {
            return reservationRepository.findByCompanyIdOrderByCreatedAtDesc(req.getCompanyId(), PageRequest.of(0, batchLimit)).getContent();
        }
        if (req.getOwnerUserId() != null) {
            return reservationRepository.findByOwnerUserIdOrderByCreatedAtDesc(req.getOwnerUserId(), PageRequest.of(0, batchLimit)).getContent();
        }
        if (wallets.size() == 1) {
            return reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(wallets.get(0).getId(), PageRequest.of(0, batchLimit)).getContent();
        }
        return reservationRepository.findAll(PageRequest.of(0, batchLimit)).getContent();
    }

    private List<HirrCreditSubscriptionRedemptionEntity> resolveTargetSubscriptionRedemptions(
            ExecuteCreditReconciliationRequest req,
            int batchLimit
    ) {
        if (req.getCompanyId() != null) {
            return subscriptionRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(req.getCompanyId());
        }
        if (req.getOwnerUserId() != null) {
            return subscriptionRedemptionRepository.findByOwnerUserIdOrderByCreatedAtDesc(req.getOwnerUserId());
        }
        return subscriptionRedemptionRepository.findAll(PageRequest.of(0, batchLimit)).getContent();
    }

    private List<HirrCreditAddonRedemptionEntity> resolveTargetAddonRedemptions(
            ExecuteCreditReconciliationRequest req,
            int batchLimit
    ) {
        if (req.getCompanyId() != null) {
            return addonRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(req.getCompanyId());
        }
        if (req.getOwnerUserId() != null) {
            return addonRedemptionRepository.findByOwnerUserIdOrderByCreatedAtDesc(req.getOwnerUserId());
        }
        return addonRedemptionRepository.findAll(PageRequest.of(0, batchLimit)).getContent();
    }

    private List<HirrCreditResumeOperationEntity> resolveTargetResumeOperations(
            ExecuteCreditReconciliationRequest req,
            int batchLimit
    ) {
        if (req.getOwnerUserId() != null) {
            return resumeOperationRepository.findByOwnerUserIdOrderByCreatedAtDesc(req.getOwnerUserId(), PageRequest.of(0, batchLimit)).getContent();
        }
        return resumeOperationRepository.findAll(PageRequest.of(0, batchLimit)).getContent();
    }

    private List<HirrCreditRecruitmentFeatureRedemptionEntity> resolveTargetRecruitmentRedemptions(
            ExecuteCreditReconciliationRequest req,
            int batchLimit
    ) {
        if (req.getCompanyId() != null) {
            return recruitmentRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(req.getCompanyId());
        }
        if (req.getOwnerUserId() != null) {
            return recruitmentRedemptionRepository.findByOwnerUserIdOrderByCreatedAtDesc(req.getOwnerUserId());
        }
        return recruitmentRedemptionRepository.findAll(PageRequest.of(0, batchLimit)).getContent();
    }

    // =========================================================================
    // SECURITY & TENANT BOUNDARY VERIFICATION (Phase G — Section 14)
    // =========================================================================

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required");
        }
        return principal;
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        if (principal == null || principal.getRole() == null) {
            return false;
        }
        return principal.getRole() == Role.SUPER_ADMIN
                || principal.getRole() == Role.SYSTEM_ADMIN
                || principal.getRole() == Role.ADMIN;
    }

    private void verifyRecoveryCaseAccess(UserPrincipal principal, HirrCreditRedemptionRecoveryCaseEntity c) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        if (c.getCompanyId() != null) {
            verifyCompanyReadAccess(principal, c.getCompanyId());
            return;
        }
        if (c.getOwnerUserId() != null && Objects.equals(c.getOwnerUserId(), principal.getId())) {
            return;
        }
        throw new UnauthorizedException("Access denied: you are not authorized to inspect or recover operation " + c.getOperationReference());
    }

    private void verifyCompanyReadAccess(UserPrincipal principal, Long companyId) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .orElseThrow(() -> new UnauthorizedException("User is not a member of company #" + companyId));
        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new UnauthorizedException("Company membership is not ACTIVE for company #" + companyId);
        }
    }

    private void verifyCompanyAdminAccess(UserPrincipal principal, Long companyId) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .orElseThrow(() -> new UnauthorizedException("User is not a member of company #" + companyId));
        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new UnauthorizedException("Company membership is not ACTIVE for company #" + companyId);
        }
        if (member.getRole() != CompanyRole.COMPANY_OWNER
                && member.getRole() != CompanyRole.COMPANY_ADMIN
                && member.getRole() != CompanyRole.RECRUITER
                && member.getRole() != CompanyRole.HIRING_MANAGER) {
            throw new UnauthorizedException("Company owner, admin, or recruiter role is required for company #" + companyId);
        }
    }

    private void recordAuditLog(
            Long entityId,
            Long companyId,
            Long actorUserId,
            String actorRole,
            String actionType,
            String previousState,
            String newState,
            String reason,
            String correlationId
    ) {
        HirrCreditDomainAuditLogEntity logEntry = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("CAUD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase())
                .entityType("HIRR_CREDIT_RECOVERY_RECONCILIATION")
                .entityId(entityId != null ? entityId : 0L)
                .companyId(companyId)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .action(actionType)
                .previousState(previousState)
                .newState(newState)
                .reason(reason)
                .correlationId(correlationId)
                .build();
        auditLogRepository.save(logEntry);
    }

    // =========================================================================
    // DTO MAPPERS
    // =========================================================================

    private CreditRedemptionRecoveryCaseDto toRecoveryCaseDto(
            HirrCreditRedemptionRecoveryCaseEntity c,
            boolean idempotentReplay
    ) {
        return CreditRedemptionRecoveryCaseDto.builder()
                .id(c.getId())
                .caseReference(c.getCaseReference())
                .workflowType(c.getWorkflowType())
                .operationReference(c.getOperationReference())
                .operationSubType(c.getOperationSubType())
                .accountPositionId(c.getAccountPositionId())
                .walletReference(c.getWalletReference())
                .accountType(c.getAccountType())
                .companyId(c.getCompanyId())
                .ownerUserId(c.getOwnerUserId())
                .businessResourceType(c.getBusinessResourceType())
                .businessResourceId(c.getBusinessResourceId())
                .expectedCredits(c.getExpectedCredits())
                .pricingDecisionReference(c.getPricingDecisionReference())
                .pricingPolicyCode(c.getPricingPolicyCode())
                .pricingPolicyVersion(c.getPricingPolicyVersion())
                .reservationReference(c.getReservationReference())
                .consumptionTxReference(c.getConsumptionTxReference())
                .releaseTxReference(c.getReleaseTxReference())
                .compensationTxReference(c.getCompensationTxReference())
                .recoveryState(c.getRecoveryState())
                .previousRecoveryState(c.getPreviousRecoveryState())
                .failureClassification(c.getFailureClassification())
                .lastFailureCode(c.getLastFailureCode())
                .lastFailureReason(c.getLastFailureReason())
                .retryCount(c.getRetryCount())
                .maxRetries(c.getMaxRetries())
                .nextRetryAt(c.getNextRetryAt())
                .lastRetryAt(c.getLastRetryAt())
                .idempotencyKey(c.getIdempotencyKey())
                .correlationId(c.getCorrelationId())
                .recoveryActionTaken(c.getRecoveryActionTaken())
                .recoveryNotes(c.getRecoveryNotes())
                .reconciledAt(c.getReconciledAt())
                .resolvedByUserId(c.getResolvedByUserId())
                .idempotentReplay(idempotentReplay)
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private CreditReconciliationFindingDto toFindingDto(HirrCreditReconciliationFindingEntity f) {
        return CreditReconciliationFindingDto.builder()
                .id(f.getId())
                .findingReference(f.getFindingReference())
                .runId(f.getRunId())
                .runReference(f.getRunReference())
                .discrepancyKey(f.getDiscrepancyKey())
                .category(f.getCategory())
                .discrepancyType(f.getDiscrepancyType())
                .severity(f.getSeverity())
                .workflowType(f.getWorkflowType())
                .accountPositionId(f.getAccountPositionId())
                .walletReference(f.getWalletReference())
                .companyId(f.getCompanyId())
                .ownerUserId(f.getOwnerUserId())
                .operationReference(f.getOperationReference())
                .reservationReference(f.getReservationReference())
                .ledgerTxReference(f.getLedgerTxReference())
                .businessResourceType(f.getBusinessResourceType())
                .businessResourceId(f.getBusinessResourceId())
                .expectedCredits(f.getExpectedCredits())
                .actualCredits(f.getActualCredits())
                .creditDiscrepancyDelta(f.getCreditDiscrepancyDelta())
                .resolutionStatus(f.getResolutionStatus())
                .correctiveActionTaken(f.getCorrectiveActionTaken())
                .correctiveTxReference(f.getCorrectiveTxReference())
                .description(f.getDescription())
                .evidenceSummary(f.getEvidenceSummary())
                .resolvedByUserId(f.getResolvedByUserId())
                .resolvedAt(f.getResolvedAt())
                .resolutionNotes(f.getResolutionNotes())
                .createdAt(f.getCreatedAt())
                .updatedAt(f.getUpdatedAt())
                .build();
    }

    private CreditReconciliationRunResultDto toRunResultDto(
            HirrCreditReconciliationRunEntity run,
            List<CreditReconciliationFindingDto> findings,
            boolean idempotentReplay
    ) {
        return CreditReconciliationRunResultDto.builder()
                .id(run.getId())
                .runReference(run.getRunReference())
                .triggerMode(run.getTriggerMode())
                .scopeType(run.getScopeType())
                .companyId(run.getCompanyId())
                .ownerUserId(run.getOwnerUserId())
                .accountPositionId(run.getAccountPositionId())
                .workflowFilter(run.getWorkflowFilter())
                .autoRepairEnabled(Boolean.TRUE.equals(run.getAutoRepairEnabled()))
                .staleThresholdMinutes(run.getStaleThresholdMinutes())
                .batchLimit(run.getBatchLimit())
                .runStatus(run.getRunStatus())
                .walletsScanned(run.getWalletsScanned() != null ? run.getWalletsScanned() : 0)
                .reservationsScanned(run.getReservationsScanned() != null ? run.getReservationsScanned() : 0)
                .redemptionsScanned(run.getRedemptionsScanned() != null ? run.getRedemptionsScanned() : 0)
                .inconsistenciesDetected(run.getInconsistenciesDetected() != null ? run.getInconsistenciesDetected() : 0)
                .autoRepairedCount(run.getAutoRepairedCount() != null ? run.getAutoRepairedCount() : 0)
                .manualReviewCount(run.getManualReviewCount() != null ? run.getManualReviewCount() : 0)
                .failedRepairsCount(run.getFailedRepairsCount() != null ? run.getFailedRepairsCount() : 0)
                .idempotencyKey(run.getIdempotencyKey())
                .correlationId(run.getCorrelationId())
                .summaryNotes(run.getSummaryNotes())
                .initiatedByUserId(run.getInitiatedByUserId())
                .idempotentReplay(idempotentReplay)
                .startedAt(run.getStartedAt())
                .completedAt(run.getCompletedAt())
                .findings(findings)
                .build();
    }
}

