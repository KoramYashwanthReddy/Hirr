package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.refund.RefundEligibilityService;
import com.hyrrapp.modules.billing.refund.dto.RefundEligibilityResponseDto;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.SupportRefundApprovalPolicyEntity;
import com.hyrrapp.modules.support.billing.entity.SupportRefundRequestEntity;
import com.hyrrapp.modules.support.billing.repository.SupportPaymentDisputeRepository;
import com.hyrrapp.modules.support.billing.repository.SupportRefundApprovalPolicyRepository;
import com.hyrrapp.modules.support.billing.repository.SupportRefundRequestRepository;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.SupportRefundAuditService;
import com.hyrrapp.modules.support.billing.service.SupportRefundRequestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportRefundRequestServiceImpl implements SupportRefundRequestService {

    private final SupportRefundRequestRepository refundRequestRepository;
    private final SupportRefundApprovalPolicyRepository approvalPolicyRepository;
    private final SupportPaymentDisputeRepository disputeRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final RefundEligibilityService eligibilityService;
    private final SupportRefundAuditService auditService;
    private final BillingSecretSanitizer sanitizer;

    private static final List<String> TERMINAL_STATUSES = List.of("REJECTED", "CANCELLED", "SUCCEEDED", "FAILED");

    @Override
    @Transactional
    public RefundRequestResponse createRefundRequest(CreateSupportRefundRequest request, UserPrincipal principal) {
        log.info("Creating support refund request for transactionId={}, amount={}",
                request.getTransactionId(), request.getRequestedAmount());

        // 1. Duplicate detection
        long activeCount = refundRequestRepository.countByTransactionIdAndStatusNotIn(
                request.getTransactionId(), TERMINAL_STATUSES);
        if (activeCount > 0) {
            throw new IllegalStateException("An active refund request already exists for transaction " + request.getTransactionId());
        }

        // 2. Fetch transaction
        PaymentTransactionEntity tx = transactionRepository.findById(request.getTransactionId())
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found with ID: " + request.getTransactionId()));

        // 3. Evaluate eligibility
        RefundEligibilityResponseDto eligibility = eligibilityService.evaluateEligibility(
                tx.getId(), tx.getBillingAccountId(), request.getRequestedAmount());

        String eligibilityOutcome = eligibility.isEligible() ? "ELIGIBLE_FOR_REVIEW" : "INELIGIBLE";
        String eligibilityReasons = eligibility.isEligible()
                ? "Transaction is verified with sufficient remaining refundable balance."
                : (eligibility.getRejectionReasons() != null && !eligibility.getRejectionReasons().isEmpty()
                ? String.join("; ", eligibility.getRejectionReasons())
                : "Eligibility criteria not met.");

        // 4. Policy Matching
        List<SupportRefundApprovalPolicyEntity> policies = approvalPolicyRepository.findByActiveTrueOrderByMinAmountAsc();
        SupportRefundApprovalPolicyEntity matchedPolicy = null;
        for (SupportRefundApprovalPolicyEntity policy : policies) {
            BigDecimal min = policy.getMinAmount() != null ? policy.getMinAmount() : BigDecimal.ZERO;
            BigDecimal max = policy.getMaxAmount();
            if (request.getRequestedAmount().compareTo(min) >= 0 && (max == null || request.getRequestedAmount().compareTo(max) <= 0)) {
                matchedPolicy = policy;
                break;
            }
        }

        int requiredLevels = matchedPolicy != null ? matchedPolicy.getRequiredApprovalLevels() : 1;
        Long policyId = matchedPolicy != null ? matchedPolicy.getId() : null;

        // 5. Generate Reference
        String reference = String.format("RREQ-%d-%04d", LocalDate.now().getYear(),
                (int) (Math.random() * 9000) + 1000);

        String actorId = principal != null ? String.valueOf(principal.getId()) : "101";
        String actorName = principal != null ? principal.getUsername() : "Support Agent";

        String initialStatus = eligibility.isEligible() ? "AWAITING_APPROVAL" : "UNDER_INVESTIGATION";

        SupportRefundRequestEntity entity = SupportRefundRequestEntity.builder()
                .refundRequestReference(reference)
                .transactionId(tx.getId())
                .billingCaseId(request.getBillingCaseId())
                .subscriptionId(tx.getSubscriptionId())
                .invoiceId(invoiceRepository.findByTransactionId(tx.getId()).map(InvoiceEntity::getId).orElse(null))
                .customerId(tx.getCustomerId())
                .customerType(tx.getCustomerType() != null ? tx.getCustomerType().name() : "INDIVIDUAL_USER")
                .customerName(tx.getCustomerName())
                .customerEmail(tx.getCustomerEmail())
                .category(request.getCategory())
                .customerReason(sanitizer.sanitize(request.getCustomerReason()))
                .internalNotes(sanitizer.sanitize(request.getInternalNotes()))
                .requestedAmount(request.getRequestedAmount())
                .approvedAmount(null)
                .currency(tx.getCurrency() != null ? tx.getCurrency() : "USD")
                .status(initialStatus)
                .eligibilityOutcome(eligibilityOutcome)
                .eligibilityReasons(eligibilityReasons)
                .approvalPolicyId(policyId)
                .requiredApprovalLevels(requiredLevels)
                .currentApprovalLevel(0)
                .requestedByUserId(actorId)
                .requestedByUserName(actorName)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        SupportRefundRequestEntity saved = refundRequestRepository.save(entity);

        auditService.logRefundEvent(saved.getId(), null, "REFUND_REQUEST_CREATED",
                null, saved.getStatus(), actorId, actorName,
                "Created refund request " + saved.getRefundRequestReference() + " for " +
                        saved.getRequestedAmount() + " " + saved.getCurrency(),
                "{\"matchedPolicy\":\"" + (matchedPolicy != null ? matchedPolicy.getPolicyCode() : "NONE") + "\"}");

        return toDto(saved, matchedPolicy != null ? matchedPolicy.getPolicyCode() : null);
    }

    @Override
    @Transactional(readOnly = true)
    public RefundRequestResponse getRefundRequestById(Long id, UserPrincipal principal) {
        SupportRefundRequestEntity entity = refundRequestRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Refund request not found with ID: " + id));
        String policyCode = resolvePolicyCode(entity.getApprovalPolicyId());
        return toDto(entity, policyCode);
    }

    @Override
    @Transactional(readOnly = true)
    public RefundRequestResponse getRefundRequestByReference(String reference, UserPrincipal principal) {
        SupportRefundRequestEntity entity = refundRequestRepository.findByRefundRequestReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Refund request not found with reference: " + reference));
        String policyCode = resolvePolicyCode(entity.getApprovalPolicyId());
        return toDto(entity, policyCode);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RefundRequestResponse> searchRefundRequests(
            String status, String category, Long customerId, Long transactionId,
            String query, Pageable pageable, UserPrincipal principal) {
        return refundRequestRepository.searchRefundRequests(status, category, customerId, transactionId, query, pageable)
                .map(entity -> toDto(entity, resolvePolicyCode(entity.getApprovalPolicyId())));
    }

    @Override
    @Transactional(readOnly = true)
    public RefundEligibilityAssessmentDto assessEligibility(Long transactionId, UserPrincipal principal) {
        PaymentTransactionEntity tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found with ID: " + transactionId));

        RefundEligibilityResponseDto eligibility = eligibilityService.evaluateEligibility(
                tx.getId(), tx.getBillingAccountId(), null);

        BigDecimal remaining = eligibility.getRemainingRefundableAmount() != null
                ? eligibility.getRemainingRefundableAmount()
                : BigDecimal.ZERO;

        // Policy match for suggested policy
        List<SupportRefundApprovalPolicyEntity> policies = approvalPolicyRepository.findByActiveTrueOrderByMinAmountAsc();
        SupportRefundApprovalPolicyEntity matchedPolicy = null;
        for (SupportRefundApprovalPolicyEntity policy : policies) {
            BigDecimal min = policy.getMinAmount() != null ? policy.getMinAmount() : BigDecimal.ZERO;
            BigDecimal max = policy.getMaxAmount();
            if (remaining.compareTo(min) >= 0 && (max == null || remaining.compareTo(max) <= 0)) {
                matchedPolicy = policy;
                break;
            }
        }

        return RefundEligibilityAssessmentDto.builder()
                .transactionId(transactionId)
                .eligible(eligibility.isEligible())
                .outcome(eligibility.isEligible() ? "ELIGIBLE" : "INELIGIBLE")
                .originalAmount(tx.getAmount())
                .remainingRefundableAmount(remaining)
                .currency(tx.getCurrency() != null ? tx.getCurrency() : "USD")
                .reasons(eligibility.getRejectionReasons() != null ? eligibility.getRejectionReasons() : Collections.emptyList())
                .suggestedPolicyCode(matchedPolicy != null ? matchedPolicy.getPolicyCode() : "POL-REFUND-TIER-1")
                .requiredApprovalLevels(matchedPolicy != null ? matchedPolicy.getRequiredApprovalLevels() : 1)
                .build();
    }

    @Override
    @Transactional
    public RefundRequestResponse cancelRefundRequest(Long id, CancelRefundRequestDto cancelDto, UserPrincipal principal) {
        SupportRefundRequestEntity entity = refundRequestRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Refund request not found with ID: " + id));

        if (TERMINAL_STATUSES.contains(entity.getStatus())) {
            throw new IllegalStateException("Cannot cancel refund request in terminal status: " + entity.getStatus());
        }

        String fromStatus = entity.getStatus();
        entity.setStatus("CANCELLED");
        entity.setCancellationReason(sanitizer.sanitize(cancelDto.getCancellationReason()));
        entity.setUpdatedAt(LocalDateTime.now());
        SupportRefundRequestEntity saved = refundRequestRepository.save(entity);

        String actorId = principal != null ? String.valueOf(principal.getId()) : "101";
        String actorName = principal != null ? principal.getUsername() : "Support Agent";

        auditService.logRefundEvent(saved.getId(), null, "REFUND_REQUEST_CANCELLED",
                fromStatus, "CANCELLED", actorId, actorName,
                "Cancelled refund request " + saved.getRefundRequestReference() + ": " + cancelDto.getCancellationReason(),
                null);

        return toDto(saved, resolvePolicyCode(saved.getApprovalPolicyId()));
    }

    @Override
    @Transactional(readOnly = true)
    public RefundDisputeStatsResponse getStats(UserPrincipal principal) {
        long totalRefundRequests = refundRequestRepository.count();
        long awaitingApprovalRefunds = refundRequestRepository.countByStatus("AWAITING_APPROVAL");
        long approvedRefunds = refundRequestRepository.countByStatus("APPROVED");
        long succeededRefunds = refundRequestRepository.countByStatus("SUCCEEDED");
        long rejectedRefunds = refundRequestRepository.countByStatus("REJECTED");

        long totalDisputes = disputeRepository.count();
        long openDisputes = disputeRepository.countByStatus("OPEN");
        long underInvestigationDisputes = disputeRepository.countByStatus("UNDER_INVESTIGATION");
        long resolvedDisputes = disputeRepository.countByStatus("RESOLVED");

        return RefundDisputeStatsResponse.builder()
                .totalRefundRequests(totalRefundRequests)
                .awaitingApprovalRefunds(awaitingApprovalRefunds)
                .approvedRefunds(approvedRefunds)
                .succeededRefunds(succeededRefunds)
                .rejectedRefunds(rejectedRefunds)
                .totalDisputes(totalDisputes)
                .openDisputes(openDisputes)
                .underInvestigationDisputes(underInvestigationDisputes)
                .resolvedDisputes(resolvedDisputes)
                .build();
    }

    private String resolvePolicyCode(Long policyId) {
        if (policyId == null) return null;
        return approvalPolicyRepository.findById(policyId)
                .map(SupportRefundApprovalPolicyEntity::getPolicyCode)
                .orElse(null);
    }

    private RefundRequestResponse toDto(SupportRefundRequestEntity entity, String policyCode) {
        return RefundRequestResponse.builder()
                .id(entity.getId())
                .refundRequestReference(entity.getRefundRequestReference())
                .transactionId(entity.getTransactionId())
                .billingCaseId(entity.getBillingCaseId())
                .subscriptionId(entity.getSubscriptionId())
                .invoiceId(entity.getInvoiceId())
                .customerId(entity.getCustomerId())
                .customerType(entity.getCustomerType())
                .customerName(entity.getCustomerName())
                .customerEmail(entity.getCustomerEmail())
                .category(entity.getCategory())
                .customerReason(entity.getCustomerReason())
                .internalNotes(entity.getInternalNotes())
                .requestedAmount(entity.getRequestedAmount())
                .approvedAmount(entity.getApprovedAmount())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .eligibilityOutcome(entity.getEligibilityOutcome())
                .eligibilityReasons(entity.getEligibilityReasons())
                .approvalPolicyId(entity.getApprovalPolicyId())
                .approvalPolicyCode(policyCode)
                .requiredApprovalLevels(entity.getRequiredApprovalLevels())
                .currentApprovalLevel(entity.getCurrentApprovalLevel())
                .rejectionReason(entity.getRejectionReason())
                .cancellationReason(entity.getCancellationReason())
                .requestedByUserId(entity.getRequestedByUserId())
                .requestedByUserName(entity.getRequestedByUserName())
                .assignedSpecialistId(entity.getAssignedSpecialistId())
                .assignedSpecialistName(entity.getAssignedSpecialistName())
                .financialRefundId(entity.getFinancialRefundId())
                .providerRefundId(entity.getProviderRefundId())
                .executedBy(entity.getExecutedBy())
                .executedAt(entity.getExecutedAt())
                .completedAt(entity.getCompletedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
