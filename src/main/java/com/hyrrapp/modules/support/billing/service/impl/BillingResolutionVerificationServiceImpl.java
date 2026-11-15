package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.InvoiceStatus;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.*;
import com.hyrrapp.modules.support.billing.repository.*;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.BillingConsolidatedAuditService;
import com.hyrrapp.modules.support.billing.service.BillingResolutionVerificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingResolutionVerificationServiceImpl implements BillingResolutionVerificationService {

    private final SupportCaseVerificationRepository verificationRepository;
    private final SupportCaseVerificationCheckRepository checkRepository;
    private final SupportBillingCaseRepository billingCaseRepository;
    private final SupportRefundRequestRepository refundRequestRepository;
    private final SupportPaymentDisputeRepository paymentDisputeRepository;
    private final SupportPlanChangeRequestRepository planChangeRequestRepository;
    private final SupportSubscriptionDiscrepancyRepository discrepancyRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingConsolidatedAuditService auditService;
    private final BillingSecretSanitizer sanitizer;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public CaseResolutionResponse submitResolution(Long caseId, SubmitCaseResolutionRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canSubmitCaseResolution()) {
            throw new AccessDeniedException("Access denied: insufficient permissions to submit billing case resolution");
        }

        SupportBillingCaseEntity billingCase = billingCaseRepository.findById(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Billing case not found with ID: " + caseId));

        Integer nextAttempt = verificationRepository.findTopByBillingCaseIdOrderByAttemptNumberDesc(caseId)
                .map(v -> v.getAttemptNumber() + 1)
                .orElse(1);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Agent " + actorId;

        String verificationRef = "BVR-" + java.time.Year.now().getValue() + "-" + String.format("%05d", (System.currentTimeMillis() % 100000));

        SupportCaseVerificationEntity verification = SupportCaseVerificationEntity.builder()
                .verificationReference(verificationRef)
                .billingCaseId(caseId)
                .caseReference(billingCase.getCaseReference())
                .caseCategory(billingCase.getCategory())
                .resolutionSummary(sanitizer.sanitize(request.getResolutionSummary()))
                .resolutionCategory(request.getResolutionCategory())
                .submittedById(actorId)
                .submittedByName(actorName)
                .submittedAt(LocalDateTime.now())
                .verificationStatus("PENDING")
                .relatedTransactionId(request.getTransactionId() != null ? request.getTransactionId() : billingCase.getTransactionId())
                .relatedRefundId(request.getRefundId())
                .relatedDisputeId(request.getDisputeId())
                .relatedSubscriptionId(request.getSubscriptionId() != null ? request.getSubscriptionId() : billingCase.getSubscriptionId())
                .relatedReconciliationId(request.getReconciliationId())
                .attemptNumber(nextAttempt)
                .build();

        SupportCaseVerificationEntity saved = verificationRepository.save(verification);

        billingCase.setStatus("PENDING_VERIFICATION");
        billingCase.setResolutionOutcome(request.getResolutionCategory());
        billingCase.setResolutionNotes(sanitizer.sanitize(request.getResolutionSummary()));
        billingCaseRepository.save(billingCase);

        auditService.recordAuditEvent(
                caseId,
                billingCase.getCaseReference(),
                saved.getId(),
                "RESOLUTION_SUBMITTED",
                billingCase.getStatus(),
                "PENDING_VERIFICATION",
                actorId,
                actorName,
                "Resolution submitted for verification (attempt " + nextAttempt + "): " + request.getResolutionCategory(),
                "{\"verificationReference\":\"" + verificationRef + "\",\"attempt\":" + nextAttempt + "}"
        );

        return toDto(saved, List.of());
    }

    @Override
    @Transactional
    public CaseResolutionResponse verifyResolution(Long caseId, Long verificationId, UserPrincipal principal) {
        if (!securityEvaluator.canVerifyCaseResolution()) {
            throw new AccessDeniedException("Access denied: insufficient permissions to verify billing case resolution");
        }

        SupportCaseVerificationEntity verification = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new IllegalArgumentException("Verification record not found with ID: " + verificationId));

        if (!verification.getBillingCaseId().equals(caseId)) {
            throw new IllegalArgumentException("Verification ID " + verificationId + " does not belong to case ID " + caseId);
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Verifier " + actorId;

        // Invariant: Separation of duties enforcement
        if (verification.getSubmittedById() != null && verification.getSubmittedById().equalsIgnoreCase(actorId)) {
            log.warn("Separation of duties violation: Actor {} attempted to verify their own submission {}", actorId, verification.getVerificationReference());
            throw new AccessDeniedException("Separation of duties violation: The submitting agent cannot verify their own case resolution.");
        }

        SupportBillingCaseEntity billingCase = billingCaseRepository.findById(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Billing case not found with ID: " + caseId));

        List<SupportCaseVerificationCheckEntity> checks = new ArrayList<>();

        // 1. Transaction Status Check
        if (verification.getRelatedTransactionId() != null || "PAYMENT_FAILURE".equalsIgnoreCase(verification.getCaseCategory())) {
            Long txId = verification.getRelatedTransactionId() != null ? verification.getRelatedTransactionId() : billingCase.getTransactionId();
            if (txId != null) {
                Optional<PaymentTransactionEntity> txOpt = paymentTransactionRepository.findById(txId);
                if (txOpt.isPresent()) {
                    PaymentTransactionEntity tx = txOpt.get();
                    boolean pass = tx.getStatus() == TransactionStatus.SUCCEEDED;
                    checks.add(SupportCaseVerificationCheckEntity.builder()
                            .verificationId(verification.getId())
                            .checkType("TRANSACTION_STATUS_CHECK")
                            .expectedCondition("Payment transaction status must be SUCCEEDED")
                            .observedCondition("Payment transaction status is " + tx.getStatus() + " (amount: " + tx.getAmount() + " " + tx.getCurrency() + ")")
                            .checkResult(pass ? "PASS" : "FAIL")
                            .sourceReference(tx.getTransactionNo() != null ? tx.getTransactionNo() : "TX-" + tx.getId())
                            .details(pass ? "Transaction confirmed succeeded" : "Transaction has not succeeded on payment provider")
                            .build());
                } else {
                    checks.add(SupportCaseVerificationCheckEntity.builder()
                            .verificationId(verification.getId())
                            .checkType("TRANSACTION_STATUS_CHECK")
                            .expectedCondition("Payment transaction must exist in authoritative records")
                            .observedCondition("Transaction ID " + txId + " not found")
                            .checkResult("FAIL")
                            .sourceReference("TX-" + txId)
                            .details("Missing authoritative transaction record")
                            .build());
                }
            }
        }

        // 2. Refund Execution Check
        if (verification.getRelatedRefundId() != null || "REFUND_REQUEST".equalsIgnoreCase(verification.getCaseCategory()) || "DISPUTED_CHARGE".equalsIgnoreCase(verification.getCaseCategory())) {
            Optional<SupportRefundRequestEntity> refundOpt = verification.getRelatedRefundId() != null ?
                    refundRequestRepository.findById(verification.getRelatedRefundId()) :
                    refundRequestRepository.findByBillingCaseId(caseId).stream().findFirst();

            if (refundOpt.isPresent()) {
                SupportRefundRequestEntity refund = refundOpt.get();
                boolean pass = "SUCCEEDED".equalsIgnoreCase(refund.getStatus());
                checks.add(SupportCaseVerificationCheckEntity.builder()
                        .verificationId(verification.getId())
                        .checkType("REFUND_EXECUTION_CHECK")
                        .expectedCondition("Refund request must be executed with status SUCCEEDED on payment gateway")
                        .observedCondition("Refund request status is " + refund.getStatus() + " (reference: " + refund.getRefundRequestReference() + ")")
                        .checkResult(pass ? "PASS" : "FAIL")
                        .sourceReference(refund.getRefundRequestReference())
                        .details(pass ? "Confirmed refund execution on payment provider" : "Refund has not completed gateway execution (current status: " + refund.getStatus() + ")")
                        .build());
            }

            if (verification.getRelatedDisputeId() != null || "DISPUTED_CHARGE".equalsIgnoreCase(verification.getCaseCategory())) {
                Optional<SupportPaymentDisputeEntity> disputeOpt = verification.getRelatedDisputeId() != null ?
                        paymentDisputeRepository.findById(verification.getRelatedDisputeId()) :
                        paymentDisputeRepository.findByBillingCaseId(caseId).stream().findFirst();

                if (disputeOpt.isPresent()) {
                    SupportPaymentDisputeEntity dispute = disputeOpt.get();
                    boolean pass = "RESOLVED".equalsIgnoreCase(dispute.getStatus()) || "WON".equalsIgnoreCase(dispute.getStatus());
                    checks.add(SupportCaseVerificationCheckEntity.builder()
                            .verificationId(verification.getId())
                            .checkType("REFUND_EXECUTION_CHECK")
                            .expectedCondition("Dispute status must be RESOLVED or WON")
                            .observedCondition("Dispute status is " + dispute.getStatus() + " (reference: " + dispute.getDisputeReference() + ")")
                            .checkResult(pass ? "PASS" : "FAIL")
                            .sourceReference(dispute.getDisputeReference())
                            .details(pass ? "Dispute resolved successfully" : "Dispute remains unresolved")
                            .build());
                }
            }
        }

        // 3. Invoice Settlement Check
        if ("INVOICE_INQUIRY".equalsIgnoreCase(verification.getCaseCategory()) || billingCase.getInvoiceId() != null) {
            Long invId = billingCase.getInvoiceId();
            if (invId != null) {
                Optional<InvoiceEntity> invOpt = invoiceRepository.findById(invId);
                if (invOpt.isPresent()) {
                    InvoiceEntity inv = invOpt.get();
                    boolean pass = inv.getStatus() == InvoiceStatus.PAID;
                    checks.add(SupportCaseVerificationCheckEntity.builder()
                            .verificationId(verification.getId())
                            .checkType("INVOICE_SETTLEMENT_CHECK")
                            .expectedCondition("Invoice status must be PAID")
                            .observedCondition("Invoice status is " + inv.getStatus() + " (number: " + inv.getInvoiceNumber() + ")")
                            .checkResult(pass ? "PASS" : "FAIL")
                            .sourceReference(inv.getInvoiceNumber() != null ? inv.getInvoiceNumber() : "INV-" + inv.getId())
                            .details(pass ? "Authoritative invoice is settled" : "Invoice is not marked PAID")
                            .build());
                }
            }
        }

        // 4. Subscription Health & Plan Change Check
        if (verification.getRelatedSubscriptionId() != null || "SUBSCRIPTION_ACCESS".equalsIgnoreCase(verification.getCaseCategory()) || "PLAN_CHANGE_ERROR".equalsIgnoreCase(verification.getCaseCategory())) {
            Long subId = verification.getRelatedSubscriptionId() != null ? verification.getRelatedSubscriptionId() : billingCase.getSubscriptionId();
            if (subId != null) {
                Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(subId);
                if (subOpt.isPresent()) {
                    SubscriptionEntity sub = subOpt.get();
                    boolean pass = sub.getStatus() == SubscriptionStatus.ACTIVE;
                    checks.add(SupportCaseVerificationCheckEntity.builder()
                            .verificationId(verification.getId())
                            .checkType("SUBSCRIPTION_HEALTH_CHECK")
                            .expectedCondition("Subscription status must be ACTIVE")
                            .observedCondition("Subscription status is " + sub.getStatus())
                            .checkResult(pass ? "PASS" : "FAIL")
                            .sourceReference("SUB-" + sub.getId())
                            .details(pass ? "Subscription active" : "Subscription is not active")
                            .build());
                }
            }

            List<SupportPlanChangeRequestEntity> planChanges = subId != null ?
                    planChangeRequestRepository.findBySubscriptionIdOrderByCreatedAtDesc(subId) : List.of();
            if (!planChanges.isEmpty()) {
                SupportPlanChangeRequestEntity pcr = planChanges.get(0);
                boolean pass = "APPLIED".equalsIgnoreCase(pcr.getStatus());
                checks.add(SupportCaseVerificationCheckEntity.builder()
                        .verificationId(verification.getId())
                        .checkType("SUBSCRIPTION_HEALTH_CHECK")
                        .expectedCondition("Plan change request must be APPLIED")
                        .observedCondition("Plan change request status is " + pcr.getStatus())
                        .checkResult(pass ? "PASS" : "FAIL")
                        .sourceReference(pcr.getRequestReference())
                        .details(pass ? "Plan change verified applied" : "Plan change status is " + pcr.getStatus())
                        .build());
            }
        }

        // 5. Discrepancy Remediation Check
        if (verification.getRelatedReconciliationId() != null || "RECONCILIATION_DISCREPANCY".equalsIgnoreCase(verification.getCaseCategory())) {
            Long subId = verification.getRelatedSubscriptionId() != null ? verification.getRelatedSubscriptionId() : billingCase.getSubscriptionId();
            List<SupportSubscriptionDiscrepancyEntity> discs = verification.getRelatedReconciliationId() != null ?
                    discrepancyRepository.findByReconciliationId(verification.getRelatedReconciliationId()) :
                    (subId != null ? discrepancyRepository.findBySubscriptionIdOrderByCreatedAtDesc(subId) : List.of());
            if (!discs.isEmpty()) {
                long unresolved = discs.stream()
                        .filter(d -> !"REMEDIATED".equalsIgnoreCase(d.getStatus()) && !"RESOLVED".equalsIgnoreCase(d.getStatus()))
                        .count();
                boolean pass = unresolved == 0;
                checks.add(SupportCaseVerificationCheckEntity.builder()
                        .verificationId(verification.getId())
                        .checkType("DISCREPANCY_REMEDIATION_CHECK")
                        .expectedCondition("All detected discrepancies must be REMEDIATED or RESOLVED")
                        .observedCondition(unresolved + " unremediated discrepancies remaining out of " + discs.size())
                        .checkResult(pass ? "PASS" : "FAIL")
                        .sourceReference("CASE-" + caseId)
                        .details(pass ? "All discrepancies resolved" : "Pending unremediated discrepancies exist")
                        .build());
            }
        }

        // Fallback check if no specific checks triggered
        if (checks.isEmpty()) {
            boolean hasSummary = verification.getResolutionSummary() != null && !verification.getResolutionSummary().isBlank();
            checks.add(SupportCaseVerificationCheckEntity.builder()
                    .verificationId(verification.getId())
                    .checkType("INVOICE_SETTLEMENT_CHECK")
                    .expectedCondition("Resolution summary must be documented with customer confirmation")
                    .observedCondition("Resolution notes documented: " + (hasSummary ? "Yes" : "No"))
                    .checkResult(hasSummary ? "PASS" : "FAIL")
                    .sourceReference("CASE-" + caseId)
                    .details("Operational resolution criteria check")
                    .build());
        }

        List<SupportCaseVerificationCheckEntity> savedChecks = checkRepository.saveAll(checks);

        boolean allPassed = savedChecks.stream().allMatch(c -> "PASS".equalsIgnoreCase(c.getCheckResult()));

        verification.setVerifyingActorId(actorId);
        verification.setVerifyingActorName(actorName);
        verification.setVerifiedAt(LocalDateTime.now());

        if (allPassed) {
            verification.setVerificationStatus("VERIFIED");
            verification.setVerificationOutcome("CONFIRMED_SUCCESSFUL");
            verification.setFailureReason(null);

            billingCase.setStatus("RESOLVED");
            billingCase.setResolvedById(actorId);
            billingCase.setResolvedByName(actorName);
            billingCase.setResolvedAt(LocalDateTime.now());

            auditService.recordAuditEvent(
                    caseId,
                    billingCase.getCaseReference(),
                    verification.getId(),
                    "VERIFICATION_SUCCEEDED",
                    "PENDING_VERIFICATION",
                    "VERIFIED",
                    actorId,
                    actorName,
                    "Resolution verification succeeded with " + savedChecks.size() + " passed checks.",
                    "{\"checksPassed\":" + savedChecks.size() + ",\"checksFailed\":0}"
            );
        } else {
            String failureReason = savedChecks.stream()
                    .filter(c -> !"PASS".equalsIgnoreCase(c.getCheckResult()))
                    .map(c -> c.getCheckType() + ": " + c.getObservedCondition())
                    .collect(Collectors.joining("; "));

            verification.setVerificationStatus("FAILED");
            verification.setVerificationOutcome("UNVERIFIED_FAILED");
            verification.setFailureReason(failureReason);

            billingCase.setStatus("VERIFICATION_FAILED");

            auditService.recordAuditEvent(
                    caseId,
                    billingCase.getCaseReference(),
                    verification.getId(),
                    "VERIFICATION_FAILED",
                    "PENDING_VERIFICATION",
                    "VERIFICATION_FAILED",
                    actorId,
                    actorName,
                    "Resolution verification failed: " + failureReason,
                    "{\"failureReason\":\"" + failureReason.replace("\"", "'") + "\"}"
            );
        }

        SupportCaseVerificationEntity updatedVerification = verificationRepository.save(verification);
        billingCaseRepository.save(billingCase);

        return toDto(updatedVerification, savedChecks);
    }

    @Override
    @Transactional
    public CaseResolutionResponse requestReverification(Long caseId, Long verificationId, RequestReverificationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canRequestCaseReverification()) {
            throw new AccessDeniedException("Access denied: insufficient permissions to request case reverification");
        }

        SupportCaseVerificationEntity previous = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new IllegalArgumentException("Verification record not found with ID: " + verificationId));

        SupportBillingCaseEntity billingCase = billingCaseRepository.findById(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Billing case not found with ID: " + caseId));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Agent " + actorId;

        int newAttempt = previous.getAttemptNumber() + 1;
        String verificationRef = "BVR-" + java.time.Year.now().getValue() + "-" + String.format("%05d", (System.currentTimeMillis() % 100000));

        SupportCaseVerificationEntity newVerification = SupportCaseVerificationEntity.builder()
                .verificationReference(verificationRef)
                .billingCaseId(caseId)
                .caseReference(billingCase.getCaseReference())
                .caseCategory(billingCase.getCategory())
                .resolutionSummary(previous.getResolutionSummary() + (request.getNewEvidenceNotes() != null ? "\nReverification Notes: " + request.getNewEvidenceNotes() : ""))
                .resolutionCategory(previous.getResolutionCategory())
                .submittedById(actorId)
                .submittedByName(actorName)
                .submittedAt(LocalDateTime.now())
                .verificationStatus("PENDING")
                .relatedTransactionId(request.getTransactionId() != null ? request.getTransactionId() : previous.getRelatedTransactionId())
                .relatedRefundId(request.getRefundId() != null ? request.getRefundId() : previous.getRelatedRefundId())
                .relatedDisputeId(request.getDisputeId() != null ? request.getDisputeId() : previous.getRelatedDisputeId())
                .relatedSubscriptionId(request.getSubscriptionId() != null ? request.getSubscriptionId() : previous.getRelatedSubscriptionId())
                .relatedReconciliationId(previous.getRelatedReconciliationId())
                .attemptNumber(newAttempt)
                .build();

        SupportCaseVerificationEntity saved = verificationRepository.save(newVerification);

        billingCase.setStatus("IN_PROGRESS");
        billingCaseRepository.save(billingCase);

        auditService.recordAuditEvent(
                caseId,
                billingCase.getCaseReference(),
                saved.getId(),
                "REVERIFICATION_REQUESTED",
                "VERIFICATION_FAILED",
                "PENDING",
                actorId,
                actorName,
                "Reverification requested (attempt " + newAttempt + "): " + request.getReverificationReason(),
                "{\"attempt\":" + newAttempt + ",\"reason\":\"" + request.getReverificationReason().replace("\"", "'") + "\"}"
        );

        return toDto(saved, List.of());
    }

    @Override
    @Transactional
    public BillingCaseResponse reopenCaseAfterFailedVerification(Long caseId, ReopenBillingCaseRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canReopenBillingCase()) {
            throw new AccessDeniedException("Access denied: insufficient permissions to reopen billing case");
        }

        SupportBillingCaseEntity billingCase = billingCaseRepository.findById(caseId)
                .orElseThrow(() -> new IllegalArgumentException("Billing case not found with ID: " + caseId));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Agent " + actorId;

        String fromStatus = billingCase.getStatus();
        billingCase.setStatus("REOPENED");
        billingCase.setResolutionOutcome(null);
        billingCase.setResolvedById(null);
        billingCase.setResolvedByName(null);
        billingCase.setResolvedAt(null);
        SupportBillingCaseEntity savedCase = billingCaseRepository.save(billingCase);

        // Update verification outcome if previous attempt exists
        verificationRepository.findTopByBillingCaseIdOrderByAttemptNumberDesc(caseId).ifPresent(v -> {
            v.setVerificationOutcome("REOPENED_FOR_INVESTIGATION");
            verificationRepository.save(v);
        });

        auditService.recordAuditEvent(
                caseId,
                billingCase.getCaseReference(),
                null,
                "CASE_REOPENED_FAILED_VERIFICATION",
                fromStatus,
                "REOPENED",
                actorId,
                actorName,
                "Case reopened following failed resolution verification: " + request.getReason(),
                "{\"reason\":\"" + (request.getReason() != null ? request.getReason().replace("\"", "'") : "") + "\"}"
        );

        return toCaseDto(savedCase);
    }

    @Override
    @Transactional(readOnly = true)
    public CaseResolutionResponse getVerificationByCaseId(Long caseId) {
        SupportCaseVerificationEntity verification = verificationRepository.findTopByBillingCaseIdOrderByAttemptNumberDesc(caseId)
                .orElseThrow(() -> new IllegalArgumentException("No verification record found for case ID: " + caseId));

        List<SupportCaseVerificationCheckEntity> checks = checkRepository.findByVerificationIdOrderByCreatedAtAsc(verification.getId());
        return toDto(verification, checks);
    }

    @Override
    @Transactional(readOnly = true)
    public CaseResolutionResponse getVerificationById(Long verificationId) {
        SupportCaseVerificationEntity verification = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new IllegalArgumentException("Verification record not found with ID: " + verificationId));

        List<SupportCaseVerificationCheckEntity> checks = checkRepository.findByVerificationIdOrderByCreatedAtAsc(verificationId);
        return toDto(verification, checks);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CaseResolutionResponse> searchVerifications(String caseCategory, String verificationStatus, String query, Pageable pageable) {
        return verificationRepository.searchVerifications(caseCategory, verificationStatus, query, pageable)
                .map(v -> {
                    List<SupportCaseVerificationCheckEntity> checks = checkRepository.findByVerificationIdOrderByCreatedAtAsc(v.getId());
                    return toDto(v, checks);
                });
    }

    private CaseResolutionResponse toDto(SupportCaseVerificationEntity v, List<SupportCaseVerificationCheckEntity> checks) {
        List<VerificationCheckDto> checkDtos = checks.stream()
                .map(c -> VerificationCheckDto.builder()
                        .id(c.getId())
                        .verificationId(c.getVerificationId())
                        .checkType(c.getCheckType())
                        .expectedCondition(c.getExpectedCondition())
                        .observedCondition(c.getObservedCondition())
                        .checkResult(c.getCheckResult())
                        .sourceReference(c.getSourceReference())
                        .details(c.getDetails())
                        .createdAt(c.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        return CaseResolutionResponse.builder()
                .id(v.getId())
                .verificationReference(v.getVerificationReference())
                .billingCaseId(v.getBillingCaseId())
                .caseReference(v.getCaseReference())
                .caseCategory(v.getCaseCategory())
                .resolutionSummary(v.getResolutionSummary())
                .resolutionCategory(v.getResolutionCategory())
                .submittedById(v.getSubmittedById())
                .submittedByName(v.getSubmittedByName())
                .submittedAt(v.getSubmittedAt())
                .verifyingActorId(v.getVerifyingActorId())
                .verifyingActorName(v.getVerifyingActorName())
                .verifiedAt(v.getVerifiedAt())
                .verificationStatus(v.getVerificationStatus())
                .verificationOutcome(v.getVerificationOutcome())
                .failureReason(v.getFailureReason())
                .relatedTransactionId(v.getRelatedTransactionId())
                .relatedRefundId(v.getRelatedRefundId())
                .relatedDisputeId(v.getRelatedDisputeId())
                .relatedSubscriptionId(v.getRelatedSubscriptionId())
                .relatedReconciliationId(v.getRelatedReconciliationId())
                .attemptNumber(v.getAttemptNumber())
                .checks(checkDtos)
                .createdAt(v.getCreatedAt())
                .updatedAt(v.getUpdatedAt())
                .build();
    }

    private BillingCaseResponse toCaseDto(SupportBillingCaseEntity entity) {
        return BillingCaseResponse.builder()
                .id(entity.getId())
                .caseId(entity.getCaseId())
                .caseReference(entity.getCaseReference())
                .ticketReference(entity.getTicketReference())
                .category(entity.getCategory())
                .title(entity.getTitle())
                .summary(entity.getSummary())
                .userId(entity.getUserId())
                .userEmail(entity.getUserEmail())
                .userName(entity.getUserName())
                .companyId(entity.getCompanyId())
                .companyName(entity.getCompanyName())
                .subscriptionId(entity.getSubscriptionId())
                .subscriptionReference(entity.getSubscriptionReference())
                .invoiceId(entity.getInvoiceId())
                .invoiceNumber(entity.getInvoiceNumber())
                .transactionId(entity.getTransactionId())
                .transactionNo(entity.getTransactionNo())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .severity(entity.getSeverity())
                .assignedSpecialistId(entity.getAssignedSpecialistId())
                .assignedSpecialistName(entity.getAssignedSpecialistName())
                .assignedTeamId(entity.getAssignedTeamId())
                .assignedTeamName(entity.getAssignedTeamName())
                .resolutionOutcome(entity.getResolutionOutcome())
                .resolutionNotes(entity.getResolutionNotes())
                .resolvedById(entity.getResolvedById())
                .resolvedByName(entity.getResolvedByName())
                .resolvedAt(entity.getResolvedAt())
                .escalationReason(entity.getEscalationReason())
                .escalatedToTeam(entity.getEscalatedToTeam())
                .escalatedAt(entity.getEscalatedAt())
                .lastActivityAt(entity.getLastActivityAt())
                .slaDueAt(entity.getSlaDueAt())
                .createdById(entity.getCreatedById())
                .createdByName(entity.getCreatedByName())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
