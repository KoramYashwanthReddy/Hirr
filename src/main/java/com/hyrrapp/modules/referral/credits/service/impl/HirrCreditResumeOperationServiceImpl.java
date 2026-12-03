package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.AddonPurchaseEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditResumeOperationEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditResumeOperationRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditPricingPolicyService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditResumeOperationService;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.resumeintelligence.alignment.dto.ResumeJobAlignmentResultDto;
import com.hyrrapp.modules.resumeintelligence.alignment.service.ResumeJobAlignmentService;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.ProfileEnrichmentOperationDto;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.TriggerEnrichmentRequest;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentOperationStatus;
import com.hyrrapp.modules.resumeintelligence.enrichment.service.CandidateProfileEnrichmentService;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.event.ResumeProcessingJobEvent;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingJobService;
import com.hyrrapp.modules.resumeintelligence.quota.dto.ResumeParsingEntitlementDto;
import com.hyrrapp.modules.resumeintelligence.quota.service.ResumeParsingQuotaService;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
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
public class HirrCreditResumeOperationServiceImpl implements HirrCreditResumeOperationService {

    private final HirrCreditResumeOperationRepository resumeOperationRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final HirrCreditPricingPolicyService pricingPolicyService;
    private final HirrCreditReservationService reservationService;

    private final UserDocumentRepository userDocumentRepository;
    private final ResumeParsingQuotaService resumeParsingQuotaService;
    private final ResumeProcessingJobService resumeProcessingJobService;
    private final ResumeProcessingJobRepository resumeProcessingJobRepository;
    private final CandidateProfileEnrichmentService candidateProfileEnrichmentService;
    private final ResumeExtractionStagingRepository stagingRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final AddonPurchaseRepository addonPurchaseRepository;

    @Autowired(required = false)
    private ResumeJobAlignmentService resumeJobAlignmentService;

    public void setResumeJobAlignmentService(ResumeJobAlignmentService resumeJobAlignmentService) {
        this.resumeJobAlignmentService = resumeJobAlignmentService;
    }

    // =========================================================================
    // 1. PREVIEW RESUME INTELLIGENCE / PARSING / ENRICHMENT OPERATION (Section 4 & 12)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public ResumeCreditOperationPreviewDto previewOperation(
            PreviewResumeCreditOperationRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getOperationType() == null || request.getOperationType().isBlank()) {
            throw new ReferralDomainException("ERR_OPERATION_TYPE_REQUIRED",
                    "operationType is required to preview a resume intelligence operation");
        }
        if (request.getDocumentId() == null) {
            throw new ReferralDomainException("ERR_DOCUMENT_ID_REQUIRED",
                    "documentId is required to preview a resume intelligence operation");
        }

        ResumeCreditOperationType opType = resolveOperationType(request.getOperationType());
        UserDocument doc = verifyAndLoadOwnedDocument(principal, request.getDocumentId());

        List<String> violations = new ArrayList<>();
        validateDocumentScanStatus(doc, violations);
        validateOperationSpecificInputs(principal, opType, doc, request.getStagingId(), request.getTargetJobId(), violations);

        // Resolve subscription plan & parser quota
        String activePlanCode = resolveActivePlanCode(principal.getId());
        ResumeParsingEntitlementDto quotaEntitlement = null;
        int allocatedQuota = 0;
        int remainingQuota = 0;
        boolean includedInQuota = false;

        if (opType == ResumeCreditOperationType.RESUME_STANDARD_PARSE
                || opType == ResumeCreditOperationType.RESUME_REPARSE_VERSION) {
            try {
                quotaEntitlement = resumeParsingQuotaService.getEntitlement(principal);
                if (quotaEntitlement != null) {
                    allocatedQuota = quotaEntitlement.getAllocatedQuota();
                    remainingQuota = quotaEntitlement.getRemainingQuota();
                    includedInQuota = quotaEntitlement.isParsingAllowed()
                            && !Boolean.TRUE.equals(request.getPreferCreditsWhenQuotaAvailable());
                    if (quotaEntitlement.getPlanCode() != null) {
                        activePlanCode = quotaEntitlement.getPlanCode();
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not resolve parser quota entitlement for user {}: {}", principal.getId(), ex.getMessage());
            }
        }

        // Check active Add-On Entitlements (Module 67)
        int availableAddonUnits = countAvailableAddonUnits(principal.getId(), opType);
        boolean coveredByAddon = !includedInQuota
                && availableAddonUnits > 0
                && !Boolean.TRUE.equals(request.getPreferCreditsWhenQuotaAvailable());

        boolean requiresCreditPayment = !includedInQuota && !coveredByAddon;
        ResumeOperationBillingMode billingMode = includedInQuota
                ? ResumeOperationBillingMode.INCLUDED_SUBSCRIPTION_QUOTA
                : (coveredByAddon
                ? ResumeOperationBillingMode.INCLUDED_ADDON_ENTITLEMENT
                : ResumeOperationBillingMode.CREDIT_PAID);

        // Resolve wallet balance
        Optional<HirrCreditAccountPositionEntity> walletOpt = accountPositionRepository
                .findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, principal.getId());
        BigDecimal availableCredits = walletOpt.map(HirrCreditAccountPositionEntity::getAvailableCredits)
                .orElse(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        String walletRef = walletOpt.map(HirrCreditAccountPositionEntity::getAccountReference).orElse(null);

        if (requiresCreditPayment && walletOpt.isPresent()) {
            HirrCreditAccountPositionEntity w = walletOpt.get();
            if (Boolean.TRUE.equals(w.getFrozenForFraud()) || w.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
                violations.add("ERR_CREDIT_ACCOUNT_FROZEN: Individual credit wallet is frozen or inactive");
            }
        }

        // Evaluate Module 65 pricing decision when credit payment is required (or for informational quote)
        CreditPricingDecisionDto pricingDecision = evaluateOperationPricingDecision(
                principal.getId(),
                opType,
                activePlanCode,
                availableCredits,
                false,
                authentication
        );

        BigDecimal creditsRequired = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (requiresCreditPayment) {
            if (pricingDecision == null || !pricingDecision.isEligible()) {
                if (pricingDecision != null && pricingDecision.getRejectionReasons() != null) {
                    violations.addAll(pricingDecision.getRejectionReasons());
                } else {
                    violations.add("ERR_PRICING_POLICY_NOT_CONFIGURED: Operation " + opType.name()
                            + " is neither covered by included quota nor eligible under active credit pricing policies");
                }
            } else {
                creditsRequired = pricingDecision.getTotalCreditRequirement();
                if (availableCredits.compareTo(creditsRequired) < 0) {
                    violations.add("ERR_INSUFFICIENT_AVAILABLE_CREDITS: Required " + creditsRequired
                            + " credits, but available balance is " + availableCredits);
                }
            }
        }

        boolean eligible = violations.isEmpty();
        String decisionCode = eligible
                ? (includedInQuota ? "ELIGIBLE_INCLUDED_QUOTA"
                : (coveredByAddon ? "ELIGIBLE_ADDON_ENTITLEMENT" : "ELIGIBLE_CREDIT_PAID"))
                : "OPERATION_INELIGIBLE";

        return ResumeCreditOperationPreviewDto.builder()
                .eligible(eligible)
                .decisionCode(decisionCode)
                .operationType(opType)
                .operationDisplayName(opType.getDisplayName())
                .featureType(opType.getFeatureType())
                .featureCode(opType.getDefaultFeatureCode())
                .documentId(doc.getId())
                .resumeVersionId(request.getResumeVersionId())
                .stagingId(request.getStagingId())
                .targetJobId(request.getTargetJobId())
                .billingMode(billingMode)
                .includedInSubscriptionQuota(includedInQuota)
                .coveredByAddonEntitlement(coveredByAddon)
                .requiresCreditPayment(requiresCreditPayment)
                .subscriptionPlanCode(activePlanCode)
                .allocatedMonthlyQuota(allocatedQuota)
                .remainingMonthlyQuota(remainingQuota)
                .availableAddonUnits(availableAddonUnits)
                .walletReference(walletRef)
                .availableCredits(availableCredits)
                .creditsRequired(creditsRequired)
                .projectedAvailableCreditsAfter(eligible && requiresCreditPayment
                        ? availableCredits.subtract(creditsRequired)
                        : availableCredits)
                .pricingDecisionReference(pricingDecision != null ? pricingDecision.getDecisionReference() : null)
                .pricingPolicyCode(pricingDecision != null ? pricingDecision.getPolicyCode() : null)
                .pricingPolicyVersion(pricingDecision != null ? pricingDecision.getPolicyVersion() : null)
                .violations(violations)
                .build();
    }

    // =========================================================================
    // 2. EXECUTE RESUME OPERATION WITH QUOTA / CREDIT COORDINATION (Sections 5–10)
    // =========================================================================

    @Override
    @Transactional
    public ResumeCreditOperationResultDto executeOperation(
            SubmitResumeCreditOperationRequest request,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (request == null || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("ERR_IDEMPOTENCY_KEY_REQUIRED",
                    "idempotencyKey is required for resume intelligence operations");
        }
        if (request.getOperationType() == null || request.getOperationType().isBlank()) {
            throw new ReferralDomainException("ERR_OPERATION_TYPE_REQUIRED",
                    "operationType is required");
        }
        if (request.getDocumentId() == null) {
            throw new ReferralDomainException("ERR_DOCUMENT_ID_REQUIRED",
                    "documentId is required");
        }

        ResumeCreditOperationType opType = resolveOperationType(request.getOperationType());
        UserDocument doc = verifyAndLoadOwnedDocument(principal, request.getDocumentId());

        String idemKey = request.getIdempotencyKey().trim();
        String fingerprint = buildRequestFingerprint(
                principal.getId(), opType, doc.getId(), request.getStagingId(), request.getTargetJobId()
        );

        // 1. Idempotency & Replay Check
        Optional<HirrCreditResumeOperationEntity> existingOpt =
                resumeOperationRepository.findWithLockByIdempotencyKey(idemKey);
        if (existingOpt.isPresent()) {
            HirrCreditResumeOperationEntity existing = existingOpt.get();
            verifyOperationOwnership(principal, existing);
            if (!existing.getRequestFingerprint().equals(fingerprint)) {
                throw new ReferralDomainException("ERR_IDEMPOTENCY_PARAMETER_MISMATCH",
                        "Idempotency key '" + idemKey + "' was already used with different resume operation parameters");
            }
            reconcileWithAuthoritativePipelineState(existing, authentication);
            if (existing.getOperationStatus() == ResumeCreditOperationStatus.COMPLETED
                    || existing.getOperationStatus() == ResumeCreditOperationStatus.PROCESSING) {
                log.info("Idempotent replay for resume operation ref={} status={}",
                        existing.getOperationReference(), existing.getOperationStatus());
                return toResultDto(existing, true, principal);
            }
            return retryOrRecoverInternal(existing, principal, authentication);
        }

        // 2. Validate Document Scan & Operation Inputs
        List<String> violations = new ArrayList<>();
        validateDocumentScanStatus(doc, violations);
        validateOperationSpecificInputs(principal, opType, doc, request.getStagingId(), request.getTargetJobId(), violations);
        if (!violations.isEmpty()) {
            throw new ReferralDomainException("ERR_RESUME_OPERATION_INVALID", String.join("; ", violations));
        }

        // 3. Determine Authoritative Billing Mode (Included Quota -> Add-On -> Credit Paid)
        String activePlanCode = resolveActivePlanCode(principal.getId());
        boolean payWithCreditsForced = Boolean.TRUE.equals(request.getPayWithCredits());

        boolean includedInQuota = false;
        if (!payWithCreditsForced
                && (opType == ResumeCreditOperationType.RESUME_STANDARD_PARSE
                || opType == ResumeCreditOperationType.RESUME_REPARSE_VERSION)) {
            ResumeParsingEntitlementDto quotaEntitlement = resumeParsingQuotaService.getEntitlement(principal);
            if (quotaEntitlement != null && quotaEntitlement.isParsingAllowed()) {
                includedInQuota = true;
                if (quotaEntitlement.getPlanCode() != null) {
                    activePlanCode = quotaEntitlement.getPlanCode();
                }
            }
        }

        AddonPurchaseEntity activeAddonPurchase = null;
        if (!includedInQuota && !payWithCreditsForced) {
            activeAddonPurchase = findFirstAvailableAddonPurchase(principal.getId(), opType).orElse(null);
        }
        boolean coveredByAddon = !includedInQuota && activeAddonPurchase != null;

        ResumeOperationBillingMode billingMode = includedInQuota
                ? ResumeOperationBillingMode.INCLUDED_SUBSCRIPTION_QUOTA
                : (coveredByAddon
                ? ResumeOperationBillingMode.INCLUDED_ADDON_ENTITLEMENT
                : ResumeOperationBillingMode.CREDIT_PAID);

        String opRef = "RCROP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

        // 4A. Path 1: Included Subscription Quota
        if (billingMode == ResumeOperationBillingMode.INCLUDED_SUBSCRIPTION_QUOTA) {
            return executeIncludedQuotaOperation(
                    principal, doc, opType, opRef, activePlanCode, idemKey, fingerprint, request
            );
        }

        // 4B. Path 2: Included Add-On Entitlement (Module 67)
        if (billingMode == ResumeOperationBillingMode.INCLUDED_ADDON_ENTITLEMENT) {
            return executeAddonCoveredOperation(
                    principal, doc, opType, opRef, activePlanCode, activeAddonPurchase, idemKey, fingerprint, request
            );
        }

        // 4C. Path 3: Credit-Paid Operation (Module 65 Pricing + Module 64 Reservation/Consumption)
        return executeCreditPaidOperation(
                principal, doc, opType, opRef, activePlanCode, idemKey, fingerprint, request, authentication
        );
    }

    // =========================================================================
    // 3. STATUS, LISTING, RECONCILIATION & EVENT HOOKS (Sections 8, 11, 12)
    // =========================================================================

    @Override
    @Transactional
    public ResumeCreditOperationResultDto getOperationStatus(
            String operationReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditResumeOperationEntity op = resumeOperationRepository.findByOperationReference(operationReference)
                .orElseThrow(() -> new ResourceNotFoundException("Resume operation not found: " + operationReference));
        verifyOperationOwnership(principal, op);
        reconcileWithAuthoritativePipelineState(op, authentication);
        return toResultDto(op, false, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ResumeCreditOperationResultDto> listOperations(
            Long documentId,
            Pageable pageable,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        if (documentId != null) {
            verifyAndLoadOwnedDocument(principal, documentId);
            List<ResumeCreditOperationResultDto> list = resumeOperationRepository
                    .findByOwnerUserIdAndDocumentIdOrderByCreatedAtDesc(principal.getId(), documentId)
                    .stream()
                    .map(o -> toResultDto(o, false, principal))
                    .toList();
            return new PageImpl<>(list, pageable, list.size());
        }
        return resumeOperationRepository.findByOwnerUserIdOrderByCreatedAtDesc(principal.getId(), pageable)
                .map(o -> toResultDto(o, false, principal));
    }

    @Override
    @Transactional
    public ResumeCreditOperationResultDto retryOrReconcileOperation(
            String operationReference,
            Authentication authentication
    ) {
        UserPrincipal principal = requireAuthenticatedPrincipal(authentication);
        HirrCreditResumeOperationEntity op = resumeOperationRepository.findWithLockByOperationReference(operationReference)
                .orElseThrow(() -> new ResourceNotFoundException("Resume operation not found: " + operationReference));
        verifyOperationOwnership(principal, op);
        return retryOrRecoverInternal(op, principal, authentication);
    }

    @Override
    @Transactional
    public void handleProcessingJobOutcome(
            String jobKey,
            ProcessingJobStatus newStatus,
            String errorMessage
    ) {
        if (jobKey == null || jobKey.isBlank() || newStatus == null) {
            return;
        }
        Optional<HirrCreditResumeOperationEntity> opOpt = resumeOperationRepository.findWithLockByProcessingJobKey(jobKey);
        if (opOpt.isEmpty()) {
            return;
        }
        HirrCreditResumeOperationEntity op = opOpt.get();
        finalizeAsyncJobOutcome(op, newStatus, errorMessage, null);
    }

    @EventListener
    @Transactional
    public void onResumeProcessingJobEvent(ResumeProcessingJobEvent event) {
        if (event == null || event.getJob() == null || event.getNewStatus() == null) {
            return;
        }
        ProcessingJobStatus newStatus = event.getNewStatus();
        if (newStatus == ProcessingJobStatus.COMPLETED
                || newStatus == ProcessingJobStatus.FAILED
                || newStatus == ProcessingJobStatus.CANCELLED) {
            handleProcessingJobOutcome(
                    event.getJob().getJobKey(),
                    newStatus,
                    event.getJob().getLastErrorMessage()
            );
        }
    }

    // =========================================================================
    // INTERNAL EXECUTION PATHS
    // =========================================================================

    private ResumeCreditOperationResultDto executeIncludedQuotaOperation(
            UserPrincipal principal,
            UserDocument doc,
            ResumeCreditOperationType opType,
            String opRef,
            String activePlanCode,
            String idemKey,
            String fingerprint,
            SubmitResumeCreditOperationRequest request
    ) {
        LocalDateTime now = LocalDateTime.now();
        String workflowType = opType == ResumeCreditOperationType.RESUME_REPARSE_VERSION
                ? "REPARSE_PIPELINE"
                : "STANDARD_PIPELINE";

        ResumeProcessingJobDto jobDto = resumeProcessingJobService.createOrGetJob(principal, doc.getId(), workflowType);

        boolean jobAlreadyCompleted = jobDto.getStatus() == ProcessingJobStatus.COMPLETED;
        boolean jobFailed = jobDto.getStatus() == ProcessingJobStatus.FAILED
                || jobDto.getStatus() == ProcessingJobStatus.CANCELLED;

        HirrCreditResumeOperationEntity op = HirrCreditResumeOperationEntity.builder()
                .operationReference(opRef)
                .operationType(opType)
                .featureType(opType.getFeatureType())
                .featureCode(opType.getDefaultFeatureCode())
                .billingMode(ResumeOperationBillingMode.INCLUDED_SUBSCRIPTION_QUOTA)
                .operationStatus(jobAlreadyCompleted ? ResumeCreditOperationStatus.COMPLETED
                        : (jobFailed ? ResumeCreditOperationStatus.FAILED : ResumeCreditOperationStatus.PROCESSING))
                .billingStatus(jobAlreadyCompleted ? ResumeCreditBillingStatus.QUOTA_CONSUMED
                        : (jobFailed ? ResumeCreditBillingStatus.RESERVATION_RELEASED : ResumeCreditBillingStatus.QUOTA_RESERVED))
                .ownerUserId(principal.getId())
                .documentId(doc.getId())
                .resumeVersionId(jobDto.getResumeVersionId())
                .processingJobId(jobDto.getId())
                .processingJobKey(jobDto.getJobKey())
                .subscriptionPlanCode(activePlanCode)
                .creditsRequired(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .creditsReserved(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .creditsConsumed(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .idempotencyKey(idemKey)
                .requestFingerprint(fingerprint)
                .correlationId(request.getCorrelationId())
                .initiatedByUserId(principal.getId())
                .startedAt(now)
                .completedAt(jobAlreadyCompleted || jobFailed ? now : null)
                .settledAt(jobAlreadyCompleted || jobFailed ? now : null)
                .build();

        op = resumeOperationRepository.save(op);
        recordAuditLog("RESUME_OP_INCLUDED_QUOTA_STARTED", op.getId(), op.getOperationReference(),
                principal.getId(), "OPERATION_INITIATED", "PROCESSING",
                "Started resume operation " + opType.name() + " using included subscription quota for doc " + doc.getId());

        return toResultDto(op, false, principal);
    }

    private ResumeCreditOperationResultDto executeAddonCoveredOperation(
            UserPrincipal principal,
            UserDocument doc,
            ResumeCreditOperationType opType,
            String opRef,
            String activePlanCode,
            AddonPurchaseEntity addonPurchase,
            String idemKey,
            String fingerprint,
            SubmitResumeCreditOperationRequest request
    ) {
        LocalDateTime now = LocalDateTime.now();
        addonPurchase.setRemainingCredits(Math.max(0, addonPurchase.getRemainingCredits() - 1));
        addonPurchase = addonPurchaseRepository.save(addonPurchase);

        HirrCreditResumeOperationEntity op = HirrCreditResumeOperationEntity.builder()
                .operationReference(opRef)
                .operationType(opType)
                .featureType(opType.getFeatureType())
                .featureCode(opType.getDefaultFeatureCode())
                .billingMode(ResumeOperationBillingMode.INCLUDED_ADDON_ENTITLEMENT)
                .operationStatus(ResumeCreditOperationStatus.PROCESSING)
                .billingStatus(ResumeCreditBillingStatus.ADDON_ENTITLEMENT_CONSUMED)
                .ownerUserId(principal.getId())
                .documentId(doc.getId())
                .resumeVersionId(request.getResumeVersionId())
                .stagingId(request.getStagingId())
                .targetJobId(request.getTargetJobId())
                .addonPurchaseId(addonPurchase.getId())
                .subscriptionPlanCode(activePlanCode)
                .creditsRequired(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .creditsReserved(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .creditsConsumed(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .idempotencyKey(idemKey)
                .requestFingerprint(fingerprint)
                .correlationId(request.getCorrelationId())
                .initiatedByUserId(principal.getId())
                .startedAt(now)
                .build();

        op = resumeOperationRepository.saveAndFlush(op);

        try {
            dispatchUnderlyingResumeOperation(principal, doc, op, request);
            if (!opType.isAsyncPipelineOperation()) {
                op.setOperationStatus(ResumeCreditOperationStatus.COMPLETED);
                op.setCompletedAt(LocalDateTime.now());
                op.setSettledAt(LocalDateTime.now());
            }
            op = resumeOperationRepository.save(op);
            return toResultDto(op, false, principal);
        } catch (Exception ex) {
            // Restore add-on unit on immediate failure
            addonPurchase.setRemainingCredits(addonPurchase.getRemainingCredits() + 1);
            addonPurchaseRepository.save(addonPurchase);

            op.setOperationStatus(ResumeCreditOperationStatus.FAILED);
            op.setBillingStatus(ResumeCreditBillingStatus.RESERVATION_RELEASED);
            op.setFailureCode("OPERATION_EXECUTION_FAILED");
            op.setFailureReason(ex.getMessage());
            op.setCompletedAt(LocalDateTime.now());
            resumeOperationRepository.save(op);
            throw new ReferralDomainException("ERR_RESUME_OPERATION_FAILED",
                    "Resume operation failed and add-on unit was restored: " + ex.getMessage());
        }
    }

    private ResumeCreditOperationResultDto executeCreditPaidOperation(
            UserPrincipal principal,
            UserDocument doc,
            ResumeCreditOperationType opType,
            String opRef,
            String activePlanCode,
            String idemKey,
            String fingerprint,
            SubmitResumeCreditOperationRequest request,
            Authentication authentication
    ) {
        HirrCreditAccountPositionEntity wallet = resolveAndLockIndividualWallet(principal.getId());
        if (Boolean.TRUE.equals(wallet.getFrozenForFraud()) || wallet.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
            throw new ReferralDomainException("ERR_CREDIT_ACCOUNT_FROZEN",
                    "Credit wallet " + wallet.getAccountReference() + " is frozen or inactive and cannot execute credit-paid resume operations");
        }

        CreditPricingDecisionDto pricingDecision = resolveOrCalculateAuthoritativePricingDecision(
                request, principal.getId(), opType, activePlanCode, wallet.getAvailableCredits(), authentication
        );

        if (request.getClientAssertedCredits() != null) {
            BigDecimal clientAmt = request.getClientAssertedCredits().setScale(2, RoundingMode.HALF_UP);
            if (clientAmt.compareTo(pricingDecision.getTotalCreditRequirement()) != 0) {
                throw new ReferralDomainException("ERR_CLIENT_PRICE_TAMPERING_DETECTED",
                        "Client-supplied credit price (" + clientAmt + ") does not match authoritative Module 65 price ("
                                + pricingDecision.getTotalCreditRequirement() + ")");
            }
        }

        if (!pricingDecision.isEligible()) {
            throw new ReferralDomainException("ERR_RESUME_OPERATION_INELIGIBLE",
                    "Resume operation rejected by pricing policy (" + pricingDecision.getEligibilityDecisionCode()
                            + "): " + String.join("; ", pricingDecision.getRejectionReasons()));
        }

        BigDecimal requiredCredits = pricingDecision.getTotalCreditRequirement();
        if (wallet.getAvailableCredits().compareTo(requiredCredits) < 0) {
            throw new ReferralDomainException("ERR_INSUFFICIENT_AVAILABLE_CREDITS",
                    "Insufficient available Hirr Credits. Required: " + requiredCredits
                            + ", Available: " + wallet.getAvailableCredits());
        }

        // Reserve Credits via Module 64 / Module 65
        ReserveCreditsFromPricingDecisionRequest reserveReq = ReserveCreditsFromPricingDecisionRequest.builder()
                .decisionReference(pricingDecision.getDecisionReference())
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .businessOperationType("RESUME_INTELLIGENCE_OPERATION")
                .businessOperationReference(opRef)
                .reservationNotes("Resume operation " + opRef + " (" + opType.name() + ") for doc " + doc.getId())
                .clientAssertedCreditAmount(requiredCredits)
                .idempotencyKey("RES-OP-RES-" + idemKey)
                .correlationId(request.getCorrelationId())
                .build();

        CreditReservationDto reservation = pricingPolicyService.reserveCreditsForPricingDecision(reserveReq, authentication);

        LocalDateTime now = LocalDateTime.now();
        HirrCreditResumeOperationEntity op = HirrCreditResumeOperationEntity.builder()
                .operationReference(opRef)
                .operationType(opType)
                .featureType(opType.getFeatureType())
                .featureCode(opType.getDefaultFeatureCode())
                .billingMode(ResumeOperationBillingMode.CREDIT_PAID)
                .operationStatus(ResumeCreditOperationStatus.PROCESSING)
                .billingStatus(ResumeCreditBillingStatus.CREDITS_RESERVED)
                .ownerUserId(principal.getId())
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .documentId(doc.getId())
                .resumeVersionId(request.getResumeVersionId())
                .stagingId(request.getStagingId())
                .targetJobId(request.getTargetJobId())
                .subscriptionPlanCode(activePlanCode)
                .pricingDecisionReference(pricingDecision.getDecisionReference())
                .pricingPolicyCode(pricingDecision.getPolicyCode())
                .pricingPolicyVersion(pricingDecision.getPolicyVersion())
                .creditsRequired(requiredCredits)
                .creditsReserved(reservation.getReservedCreditAmount())
                .creditsConsumed(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .reservationId(reservation.getId())
                .reservationReference(reservation.getReservationReference())
                .idempotencyKey(idemKey)
                .requestFingerprint(fingerprint)
                .correlationId(request.getCorrelationId())
                .initiatedByUserId(principal.getId())
                .startedAt(now)
                .build();

        op = resumeOperationRepository.saveAndFlush(op);

        recordAuditLog("RESUME_OP_CREDITS_RESERVED", op.getId(), op.getOperationReference(),
                principal.getId(), "ELIGIBILITY_VALIDATED", "CREDITS_RESERVED",
                "Reserved " + requiredCredits + " credits (reservation=" + reservation.getReservationReference()
                        + ") for " + opType.name() + " on doc " + doc.getId());

        // Dispatch to authoritative resume pipeline or enrichment service
        try {
            dispatchUnderlyingResumeOperation(principal, doc, op, request);
        } catch (Exception ex) {
            log.warn("Resume operation {} failed during execution; releasing credit reservation {}: {}",
                    opRef, reservation.getReservationReference(), ex.getMessage());
            releaseReservationSafely(op, "Resume operation failed before completion: " + ex.getMessage(), authentication);
            op.setOperationStatus(ResumeCreditOperationStatus.FAILED);
            op.setBillingStatus(ResumeCreditBillingStatus.RESERVATION_RELEASED);
            op.setFailureCode("OPERATION_EXECUTION_FAILED");
            op.setFailureReason(ex.getMessage());
            op.setCompletedAt(LocalDateTime.now());
            op.setSettledAt(LocalDateTime.now());
            resumeOperationRepository.save(op);

            recordAuditLog("RESUME_OP_FAILED_RESERVATION_RELEASED", op.getId(), op.getOperationReference(),
                    principal.getId(), "CREDITS_RESERVED", "RESERVATION_RELEASED",
                    "Released reservation " + reservation.getReservationReference() + " after operation failure: " + ex.getMessage());

            throw new ReferralDomainException("ERR_RESUME_OPERATION_FAILED",
                    "Resume operation failed and reserved credits were released: " + ex.getMessage());
        }

        // For synchronous operations (PROFILE_ENRICHMENT, RESUME_INTELLIGENCE_DEEP_INSIGHTS),
        // or if the async processing job already finished synchronously, finalize credit consumption now.
        if (!opType.isAsyncPipelineOperation()) {
            consumeReservedCreditsForCompletedOperation(op, authentication);
        } else {
            reconcileWithAuthoritativePipelineState(op, authentication);
        }

        op = resumeOperationRepository.save(op);
        return toResultDto(op, false, principal);
    }

    private void dispatchUnderlyingResumeOperation(
            UserPrincipal principal,
            UserDocument doc,
            HirrCreditResumeOperationEntity op,
            SubmitResumeCreditOperationRequest request
    ) {
        switch (op.getOperationType()) {
            case RESUME_STANDARD_PARSE, RESUME_REPARSE_VERSION -> {
                String workflowType = op.getOperationType() == ResumeCreditOperationType.RESUME_REPARSE_VERSION
                        ? "REPARSE_PIPELINE"
                        : "STANDARD_PIPELINE";
                String preAllocatedJobKey = "job_" + doc.getId() + "_" + op.getOperationReference().toLowerCase(Locale.ROOT);
                ResumeProcessingJobDto jobDto = resumeProcessingJobService.createCreditBackedJob(
                        principal,
                        doc.getId(),
                        workflowType,
                        preAllocatedJobKey,
                        op.getOperationReference(),
                        op.getBillingMode().name(),
                        op.getReservationReference()
                );
                op.setProcessingJobId(jobDto.getId());
                op.setProcessingJobKey(jobDto.getJobKey());
                if (jobDto.getResumeVersionId() != null) {
                    op.setResumeVersionId(jobDto.getResumeVersionId());
                }
            }
            case PROFILE_ENRICHMENT -> {
                TriggerEnrichmentRequest enrichReq = new TriggerEnrichmentRequest();
                enrichReq.setStagingId(request.getStagingId());
                ProfileEnrichmentOperationDto enrichDto = candidateProfileEnrichmentService.triggerEnrichment(principal, enrichReq);
                if (enrichDto == null || enrichDto.getStatus() == EnrichmentOperationStatus.FAILED) {
                    throw new ReferralDomainException("ERR_PROFILE_ENRICHMENT_FAILED",
                            "Profile enrichment did not complete successfully");
                }
                op.setEnrichmentOperationId(enrichDto.getId());
                op.setEnrichmentKey(enrichDto.getEnrichmentKey());
            }
            case RESUME_INTELLIGENCE_DEEP_INSIGHTS -> {
                if (resumeJobAlignmentService != null && request.getTargetJobId() != null) {
                    ResumeJobAlignmentResultDto alignment = resumeJobAlignmentService.analyzeAlignment(
                            principal, request.getTargetJobId(), doc.getId(), principal.getId()
                    );
                    if (alignment == null) {
                        throw new ReferralDomainException("ERR_RESUME_ALIGNMENT_FAILED",
                                "Resume job-requirement alignment returned no result");
                    }
                }
            }
        }
    }

    private void reconcileWithAuthoritativePipelineState(
            HirrCreditResumeOperationEntity op,
            Authentication authentication
    ) {
        if (op.getProcessingJobKey() == null || op.getProcessingJobKey().isBlank()) {
            return;
        }
        if (op.getOperationStatus() != ResumeCreditOperationStatus.PROCESSING
                && op.getBillingStatus() != ResumeCreditBillingStatus.CREDITS_RESERVED
                && op.getBillingStatus() != ResumeCreditBillingStatus.QUOTA_RESERVED) {
            return;
        }

        Optional<ResumeProcessingJobEntity> jobOpt = resumeProcessingJobRepository.findByJobKey(op.getProcessingJobKey());
        if (jobOpt.isEmpty()) {
            return;
        }
        ResumeProcessingJobEntity job = jobOpt.get();
        if (job.getStatus() == ProcessingJobStatus.COMPLETED
                || job.getStatus() == ProcessingJobStatus.FAILED
                || job.getStatus() == ProcessingJobStatus.CANCELLED) {
            finalizeAsyncJobOutcome(op, job.getStatus(), job.getLastErrorMessage(), authentication);
        }
    }

    private void finalizeAsyncJobOutcome(
            HirrCreditResumeOperationEntity op,
            ProcessingJobStatus jobStatus,
            String errorMessage,
            Authentication authentication
    ) {
        if (jobStatus == ProcessingJobStatus.COMPLETED) {
            if (op.getBillingMode() == ResumeOperationBillingMode.CREDIT_PAID
                    && op.getBillingStatus() == ResumeCreditBillingStatus.CREDITS_RESERVED) {
                consumeReservedCreditsForCompletedOperation(op, authentication);
            } else if (op.getBillingMode() == ResumeOperationBillingMode.INCLUDED_SUBSCRIPTION_QUOTA) {
                op.setOperationStatus(ResumeCreditOperationStatus.COMPLETED);
                op.setBillingStatus(ResumeCreditBillingStatus.QUOTA_CONSUMED);
                op.setCompletedAt(LocalDateTime.now());
                op.setSettledAt(LocalDateTime.now());
            } else {
                op.setOperationStatus(ResumeCreditOperationStatus.COMPLETED);
                op.setCompletedAt(LocalDateTime.now());
                op.setSettledAt(LocalDateTime.now());
            }
            resumeOperationRepository.save(op);
        } else if (jobStatus == ProcessingJobStatus.FAILED || jobStatus == ProcessingJobStatus.CANCELLED) {
            if (op.getBillingMode() == ResumeOperationBillingMode.CREDIT_PAID
                    && op.getBillingStatus() == ResumeCreditBillingStatus.CREDITS_RESERVED) {
                releaseReservationSafely(op,
                        errorMessage != null ? errorMessage : "Async resume processing job " + jobStatus.name(),
                        authentication);
                op.setBillingStatus(ResumeCreditBillingStatus.RESERVATION_RELEASED);
            } else if (op.getBillingMode() == ResumeOperationBillingMode.INCLUDED_SUBSCRIPTION_QUOTA) {
                op.setBillingStatus(ResumeCreditBillingStatus.RESERVATION_RELEASED);
            }
            op.setOperationStatus(jobStatus == ProcessingJobStatus.CANCELLED
                    ? ResumeCreditOperationStatus.CANCELLED
                    : ResumeCreditOperationStatus.FAILED);
            op.setFailureCode("PIPELINE_" + jobStatus.name());
            op.setFailureReason(errorMessage);
            op.setCompletedAt(LocalDateTime.now());
            op.setSettledAt(LocalDateTime.now());
            resumeOperationRepository.save(op);
        }
    }

    private void consumeReservedCreditsForCompletedOperation(
            HirrCreditResumeOperationEntity op,
            Authentication authentication
    ) {
        if (op.getBillingStatus() == ResumeCreditBillingStatus.CREDITS_CONSUMED) {
            return;
        }
        try {
            ConsumeCreditReservationRequest consumeReq = ConsumeCreditReservationRequest.builder()
                    .reservationReference(op.getReservationReference())
                    .consumptionAmount(op.getCreditsRequired())
                    .businessOperationReference(op.getOperationReference())
                    .consumptionNotes("Completed resume operation " + op.getOperationReference()
                            + " (" + op.getOperationType().name() + ")")
                    .idempotencyKey("RES-OP-CON-" + op.getIdempotencyKey())
                    .correlationId(op.getCorrelationId())
                    .build();

            CreditConsumptionResultDto consumeResult =
                    reservationService.consumeReservation(consumeReq, authentication);

            op.setOperationStatus(ResumeCreditOperationStatus.COMPLETED);
            op.setBillingStatus(ResumeCreditBillingStatus.CREDITS_CONSUMED);
            op.setCreditsConsumed(consumeResult.getConsumedCreditAmount());
            op.setConsumptionLedgerTxRef(consumeResult.getConsumptionLedgerTxReference());
            op.setReconciliationRequired(false);
            op.setCompletedAt(LocalDateTime.now());
            op.setSettledAt(LocalDateTime.now());

            if (op.getProcessingJobKey() != null) {
                resumeProcessingJobRepository.findByJobKey(op.getProcessingJobKey()).ifPresent(job -> {
                    job.setCreditConsumptionTxRef(consumeResult.getConsumptionLedgerTxReference());
                    resumeProcessingJobRepository.save(job);
                });
            }

            recordAuditLog("RESUME_OP_CREDITS_CONSUMED", op.getId(), op.getOperationReference(),
                    op.getOwnerUserId(), "CREDITS_RESERVED", "CREDITS_CONSUMED",
                    "Consumed " + consumeResult.getConsumedCreditAmount() + " credits (tx="
                            + consumeResult.getConsumptionLedgerTxReference() + ") for " + op.getOperationType().name());
        } catch (Exception ex) {
            log.error("Credit consumption failed after resume operation {} succeeded; marking for reconciliation: {}",
                    op.getOperationReference(), ex.getMessage());
            op.setOperationStatus(ResumeCreditOperationStatus.RECONCILIATION_REQUIRED);
            op.setBillingStatus(ResumeCreditBillingStatus.RECONCILIATION_REQUIRED);
            op.setReconciliationRequired(true);
            op.setReconciliationNotes("Processing succeeded, but credit consumption failed: " + ex.getMessage());
            op.setFailureCode("CREDIT_CONSUMPTION_RECONCILIATION_REQUIRED");
            op.setFailureReason(ex.getMessage());
        }
    }

    private ResumeCreditOperationResultDto retryOrRecoverInternal(
            HirrCreditResumeOperationEntity op,
            UserPrincipal principal,
            Authentication authentication
    ) {
        reconcileWithAuthoritativePipelineState(op, authentication);

        if (op.getOperationStatus() == ResumeCreditOperationStatus.COMPLETED
                && op.getBillingStatus() == ResumeCreditBillingStatus.CREDITS_CONSUMED) {
            return toResultDto(op, true, principal);
        }

        // Case 1: Operation succeeded in pipeline/enrichment, but credit consumption needed reconciliation
        if (Boolean.TRUE.equals(op.getReconciliationRequired())
                && op.getBillingMode() == ResumeOperationBillingMode.CREDIT_PAID
                && op.getReservationReference() != null
                && op.getConsumptionLedgerTxRef() == null) {
            op.setRetryCount((op.getRetryCount() != null ? op.getRetryCount() : 0) + 1);
            consumeReservedCreditsForCompletedOperation(op, authentication);
            op = resumeOperationRepository.save(op);
            return toResultDto(op, false, principal);
        }

        // Case 2: Async pipeline job failed while reservation was still held -> release reservation or retry job
        if (op.getProcessingJobId() != null && op.getOperationType().isAsyncPipelineOperation()) {
            Optional<ResumeProcessingJobEntity> jobOpt = resumeProcessingJobRepository.findById(op.getProcessingJobId());
            if (jobOpt.isPresent()) {
                ResumeProcessingJobEntity job = jobOpt.get();
                if (job.getStatus() == ProcessingJobStatus.COMPLETED) {
                    finalizeAsyncJobOutcome(op, ProcessingJobStatus.COMPLETED, null, authentication);
                    return toResultDto(op, false, principal);
                }
                if (job.getStatus() == ProcessingJobStatus.FAILED || job.getStatus() == ProcessingJobStatus.CANCELLED) {
                    if (op.getBillingStatus() == ResumeCreditBillingStatus.CREDITS_RESERVED) {
                        finalizeAsyncJobOutcome(op, job.getStatus(), job.getLastErrorMessage(), authentication);
                    }
                    return toResultDto(op, false, principal);
                }
            }
        }

        return toResultDto(op, false, principal);
    }

    private void releaseReservationSafely(
            HirrCreditResumeOperationEntity op,
            String reason,
            Authentication authentication
    ) {
        if (op.getReservationReference() == null || op.getReservationReference().isBlank()) {
            return;
        }
        try {
            ReleaseCreditReservationRequest releaseReq = ReleaseCreditReservationRequest.builder()
                    .reservationReference(op.getReservationReference())
                    .releaseReason(reason)
                    .idempotencyKey("RES-OP-REL-" + op.getIdempotencyKey())
                    .correlationId(op.getCorrelationId())
                    .build();
            reservationService.releaseReservation(releaseReq, authentication);
        } catch (Exception ex) {
            log.error("Failed to release reservation {} for resume operation {}: {}",
                    op.getReservationReference(), op.getOperationReference(), ex.getMessage());
        }
    }

    // =========================================================================
    // HELPER & VALIDATION METHODS
    // =========================================================================

    private ResumeCreditOperationType resolveOperationType(String rawType) {
        return ResumeCreditOperationType.fromString(rawType)
                .orElseThrow(() -> new ReferralDomainException("ERR_UNSUPPORTED_RESUME_CREDIT_OPERATION",
                        "Unsupported resume intelligence operation type: " + rawType));
    }

    private UserDocument verifyAndLoadOwnedDocument(UserPrincipal principal, Long documentId) {
        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found with ID: " + documentId));
        if (doc.getUser() == null || !doc.getUser().getId().equals(principal.getId())) {
            if (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SYSTEM_ADMIN && principal.getRole() != Role.SUPER_ADMIN) {
                throw new UnauthorizedException("Access denied: You do not own resume document " + documentId);
            }
        }
        if (Boolean.FALSE.equals(doc.getActive())) {
            throw new ReferralDomainException("ERR_RESUME_DOCUMENT_INACTIVE",
                    "Resume document " + documentId + " is inactive or deleted");
        }
        return doc;
    }

    private void validateDocumentScanStatus(UserDocument doc, List<String> violations) {
        if (doc.getScanStatus() != null) {
            String scan = doc.getScanStatus().toUpperCase(Locale.ROOT);
            if (scan.contains("INFECTED") || scan.contains("QUARANTINED") || scan.contains("SCAN_FAILED")) {
                violations.add("ERR_DOCUMENT_SCAN_UNSAFE: Document " + doc.getId()
                        + " has scan status " + scan + " and cannot be processed");
            }
        }
    }

    private void validateOperationSpecificInputs(
            UserPrincipal principal,
            ResumeCreditOperationType opType,
            UserDocument doc,
            Long stagingId,
            Long targetJobId,
            List<String> violations
    ) {
        if (opType == ResumeCreditOperationType.PROFILE_ENRICHMENT) {
            if (stagingId == null) {
                violations.add("ERR_STAGING_ID_REQUIRED: stagingId is required for PROFILE_ENRICHMENT");
                return;
            }
            Optional<ResumeExtractionStagingEntity> stagingOpt = stagingRepository.findById(stagingId);
            if (stagingOpt.isEmpty()) {
                violations.add("ERR_STAGING_NOT_FOUND: Resume extraction staging record not found: " + stagingId);
                return;
            }
            ResumeExtractionStagingEntity staging = stagingOpt.get();
            if (staging.getCandidate() == null || !staging.getCandidate().getId().equals(principal.getId())) {
                throw new UnauthorizedException("Access denied: You do not own staging record " + stagingId);
            }
            if (staging.getDocument() != null && !staging.getDocument().getId().equals(doc.getId())) {
                violations.add("ERR_STAGING_DOCUMENT_MISMATCH: Staging record " + stagingId
                        + " does not belong to document " + doc.getId());
            }
            if (staging.getStatus() != ReviewWorkflowStatus.APPROVED) {
                violations.add("ERR_STAGING_NOT_APPROVED: Resume staging record must be APPROVED before profile enrichment (current: "
                        + staging.getStatus() + ")");
            }
        } else if (opType == ResumeCreditOperationType.RESUME_INTELLIGENCE_DEEP_INSIGHTS) {
            if (targetJobId == null) {
                violations.add("ERR_TARGET_JOB_ID_REQUIRED: targetJobId is required for RESUME_INTELLIGENCE_DEEP_INSIGHTS");
            }
        }
    }

    private String resolveActivePlanCode(Long userId) {
        List<SubscriptionEntity> subs = subscriptionRepository.findActiveSubscriptionsByUserId(userId);
        if (subs == null || subs.isEmpty()) {
            return "FREE";
        }
        SubscriptionEntity sub = subs.get(0);
        return subscriptionPlanRepository.findById(sub.getPlanId())
                .map(SubscriptionPlanEntity::getCode)
                .orElse("FREE");
    }

    private int countAvailableAddonUnits(Long userId, ResumeCreditOperationType opType) {
        List<AddonPurchaseEntity> purchases = addonPurchaseRepository
                .findByAccountIdAndAudience(userId, PlanAudience.INDIVIDUAL_USER);
        if (purchases == null || purchases.isEmpty()) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        return purchases.stream()
                .filter(p -> matchesAddonForOperation(p, opType))
                .filter(p -> p.getRemainingCredits() != null && p.getRemainingCredits() > 0)
                .filter(p -> p.getExpiresAt() == null || p.getExpiresAt().isAfter(now))
                .filter(p -> p.getPurchaseStatus() == null || "ACTIVE".equalsIgnoreCase(p.getPurchaseStatus()))
                .mapToInt(AddonPurchaseEntity::getRemainingCredits)
                .sum();
    }

    private Optional<AddonPurchaseEntity> findFirstAvailableAddonPurchase(Long userId, ResumeCreditOperationType opType) {
        List<AddonPurchaseEntity> purchases = addonPurchaseRepository
                .findByAccountIdAndAudience(userId, PlanAudience.INDIVIDUAL_USER);
        if (purchases == null || purchases.isEmpty()) {
            return Optional.empty();
        }
        LocalDateTime now = LocalDateTime.now();
        return purchases.stream()
                .filter(p -> matchesAddonForOperation(p, opType))
                .filter(p -> p.getRemainingCredits() != null && p.getRemainingCredits() > 0)
                .filter(p -> p.getExpiresAt() == null || p.getExpiresAt().isAfter(now))
                .filter(p -> p.getPurchaseStatus() == null || "ACTIVE".equalsIgnoreCase(p.getPurchaseStatus()))
                .findFirst();
    }

    private boolean matchesAddonForOperation(AddonPurchaseEntity purchase, ResumeCreditOperationType opType) {
        if (purchase.getAddonCode() == null) {
            return false;
        }
        String featureCode = purchase.getAddonCode().toUpperCase(Locale.ROOT);
        return switch (opType) {
            case RESUME_STANDARD_PARSE, RESUME_REPARSE_VERSION ->
                    featureCode.contains("RESUME_PARS") || featureCode.contains("PARSE");
            case PROFILE_ENRICHMENT ->
                    featureCode.contains("ENRICH");
            case RESUME_INTELLIGENCE_DEEP_INSIGHTS ->
                    featureCode.contains("INTELLIGENCE") || featureCode.contains("ALIGNMENT") || featureCode.contains("INSIGHT");
        };
    }

    private CreditPricingDecisionDto resolveOrCalculateAuthoritativePricingDecision(
            SubmitResumeCreditOperationRequest request,
            Long userId,
            ResumeCreditOperationType opType,
            String activePlanCode,
            BigDecimal availableCredits,
            Authentication authentication
    ) {
        if (request.getPricingDecisionReference() != null && !request.getPricingDecisionReference().isBlank()) {
            CreditPricingDecisionDto existingDec = pricingPolicyService.getPricingDecisionByReference(
                    request.getPricingDecisionReference().trim(), authentication
            );
            if (existingDec.getFeatureType() != opType.getFeatureType()) {
                throw new ReferralDomainException("ERR_PRICING_DECISION_FEATURE_MISMATCH",
                        "Pricing decision " + existingDec.getDecisionReference() + " was issued for feature type "
                                + existingDec.getFeatureType() + ", not " + opType.getFeatureType());
            }
            if (!Objects.equals(existingDec.getOwnerUserId(), userId)) {
                throw new ReferralDomainException("ERR_PRICING_DECISION_TENANT_MISMATCH",
                        "Pricing decision " + existingDec.getDecisionReference() + " does not belong to user " + userId);
            }
            return existingDec;
        }
        return evaluateOperationPricingDecision(userId, opType, activePlanCode, availableCredits, true, authentication);
    }

    private CreditPricingDecisionDto evaluateOperationPricingDecision(
            Long userId,
            ResumeCreditOperationType opType,
            String activePlanCode,
            BigDecimal availableCredits,
            boolean persistQuote,
            Authentication authentication
    ) {
        CalculateCreditPriceRequest calcReq = CalculateCreditPriceRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(userId)
                .featureType(opType.getFeatureType())
                .featureCode(opType.getDefaultFeatureCode())
                .currentSubscriptionPlanCode(activePlanCode)
                .quantity(1)
                .availableCreditsOverride(availableCredits)
                .persistDecisionQuote(persistQuote)
                .build();
        try {
            return pricingPolicyService.calculateRedemptionPrice(calcReq, authentication);
        } catch (Exception ex) {
            log.debug("No pricing policy resolved for resume operation {}: {}", opType.name(), ex.getMessage());
            return null;
        }
    }

    private HirrCreditAccountPositionEntity resolveAndLockIndividualWallet(Long userId) {
        return accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(
                        HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, userId)
                .orElseThrow(() -> new ReferralDomainException("ERR_CREDIT_WALLET_NOT_FOUND",
                        "No Hirr Credits wallet found for user " + userId));
    }

    private UserPrincipal requireAuthenticatedPrincipal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authentication is required for resume intelligence operations");
        }
        return principal;
    }

    private void verifyOperationOwnership(UserPrincipal principal, HirrCreditResumeOperationEntity op) {
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (!Objects.equals(op.getOwnerUserId(), principal.getId())) {
            throw new UnauthorizedException("User is not authorized to access resume operation " + op.getOperationReference());
        }
    }

    private String buildRequestFingerprint(
            Long userId,
            ResumeCreditOperationType opType,
            Long documentId,
            Long stagingId,
            Long targetJobId
    ) {
        String raw = String.format("%s|%s|%s|%s|%s",
                userId,
                opType.name(),
                documentId,
                stagingId != null ? stagingId : "NONE",
                targetJobId != null ? targetJobId : "NONE");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            return raw;
        }
    }

    private void recordAuditLog(
            String eventType,
            Long entityId,
            String entityRef,
            Long actorUserId,
            String prevState,
            String newState,
            String summary
    ) {
        HirrCreditDomainAuditLogEntity logEntity = HirrCreditDomainAuditLogEntity.builder()
                .auditReference("HCAUD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase())
                .entityType("HIRR_CREDIT_RESUME_OPERATION")
                .entityId(entityId)
                .actorUserId(actorUserId)
                .actorRole("USER")
                .action(eventType)
                .previousState(prevState)
                .newState(newState)
                .reason(entityRef + ": " + summary)
                .build();
        auditLogRepository.save(logEntity);
    }

    private ResumeCreditOperationResultDto toResultDto(
            HirrCreditResumeOperationEntity entity,
            boolean idempotentReplay,
            UserPrincipal principal
    ) {
        BigDecimal remainingCredits = accountPositionRepository
                .findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, entity.getOwnerUserId())
                .map(HirrCreditAccountPositionEntity::getAvailableCredits)
                .orElse(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

        Integer remainingQuota = null;
        try {
            if (principal != null && Objects.equals(principal.getId(), entity.getOwnerUserId())) {
                ResumeParsingEntitlementDto ent = resumeParsingQuotaService.getEntitlement(principal);
                if (ent != null) {
                    remainingQuota = ent.getRemainingQuota();
                }
            }
        } catch (Exception ignored) {
        }

        String jobStatus = null;
        if (entity.getProcessingJobKey() != null) {
            jobStatus = resumeProcessingJobRepository.findByJobKey(entity.getProcessingJobKey())
                    .map(j -> j.getStatus().name())
                    .orElse(null);
        }

        return ResumeCreditOperationResultDto.builder()
                .id(entity.getId())
                .operationReference(entity.getOperationReference())
                .operationType(entity.getOperationType())
                .featureType(entity.getFeatureType())
                .featureCode(entity.getFeatureCode())
                .billingMode(entity.getBillingMode())
                .operationStatus(entity.getOperationStatus())
                .billingStatus(entity.getBillingStatus())
                .ownerUserId(entity.getOwnerUserId())
                .walletReference(entity.getWalletReference())
                .documentId(entity.getDocumentId())
                .resumeVersionId(entity.getResumeVersionId())
                .stagingId(entity.getStagingId())
                .targetJobId(entity.getTargetJobId())
                .processingJobId(entity.getProcessingJobId())
                .processingJobKey(entity.getProcessingJobKey())
                .processingJobStatus(jobStatus)
                .quotaUsageOperationId(entity.getQuotaUsageOperationId())
                .addonPurchaseId(entity.getAddonPurchaseId())
                .enrichmentOperationId(entity.getEnrichmentOperationId())
                .enrichmentKey(entity.getEnrichmentKey())
                .subscriptionPlanCode(entity.getSubscriptionPlanCode())
                .pricingDecisionReference(entity.getPricingDecisionReference())
                .pricingPolicyCode(entity.getPricingPolicyCode())
                .pricingPolicyVersion(entity.getPricingPolicyVersion())
                .creditsRequired(entity.getCreditsRequired())
                .creditsReserved(entity.getCreditsReserved())
                .creditsConsumed(entity.getCreditsConsumed())
                .remainingAvailableCredits(remainingCredits)
                .remainingMonthlyQuota(remainingQuota)
                .reservationReference(entity.getReservationReference())
                .consumptionLedgerTxRef(entity.getConsumptionLedgerTxRef())
                .reversalLedgerTxRef(entity.getReversalLedgerTxRef())
                .idempotencyKey(entity.getIdempotencyKey())
                .idempotentReplay(idempotentReplay)
                .reconciliationRequired(Boolean.TRUE.equals(entity.getReconciliationRequired()))
                .failureCode(entity.getFailureCode())
                .failureReason(entity.getFailureReason())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .settledAt(entity.getSettledAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

