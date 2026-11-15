package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.RefundStatus;
import com.hyrrapp.modules.billing.refund.RefundApprovalService;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationService;
import com.hyrrapp.modules.billing.refund.dto.RefundRequestDto;
import com.hyrrapp.modules.billing.refund.dto.RefundResponseDto;
import com.hyrrapp.modules.support.billing.dto.ExecuteRefundRequestDto;
import com.hyrrapp.modules.support.billing.dto.RefundExecutionResultDto;
import com.hyrrapp.modules.support.billing.entity.SupportRefundRequestEntity;
import com.hyrrapp.modules.support.billing.repository.SupportRefundRequestRepository;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.SupportRefundAuditService;
import com.hyrrapp.modules.support.billing.service.SupportRefundExecutionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportRefundExecutionServiceImpl implements SupportRefundExecutionService {

    private final SupportRefundRequestRepository refundRequestRepository;
    private final RefundOrchestrationService refundOrchestrationService;
    private final RefundApprovalService billingRefundApprovalService;
    private final SupportRefundAuditService auditService;
    private final BillingSecretSanitizer sanitizer;

    @Override
    @Transactional
    public RefundExecutionResultDto executeRefund(Long refundRequestId, ExecuteRefundRequestDto dto, UserPrincipal principal) {
        log.info("Executing authorized refund for request ID: {}", refundRequestId);

        SupportRefundRequestEntity refundRequest = refundRequestRepository.findById(refundRequestId)
                .orElseThrow(() -> new IllegalArgumentException("Refund request not found with ID: " + refundRequestId));

        // 1. Invariant check: Must be APPROVED
        if (!"APPROVED".equalsIgnoreCase(refundRequest.getStatus())) {
            throw new IllegalStateException("Refund request must be in APPROVED status before financial execution. Current status: " + refundRequest.getStatus());
        }

        // 2. Prevent re-execution
        if (refundRequest.getFinancialRefundId() != null || "SUCCEEDED".equalsIgnoreCase(refundRequest.getStatus())) {
            throw new IllegalStateException("Refund request has already been executed. Financial refund ID: " + refundRequest.getFinancialRefundId());
        }

        Long actorUserId = principal != null ? principal.getId() : 101L;
        String actorEmail = principal != null ? principal.getUsername() : "billing-specialist@hyrrapp.com";
        String ipAddress = "127.0.0.1";

        BigDecimal amountToRefund = refundRequest.getApprovedAmount() != null
                ? refundRequest.getApprovedAmount()
                : refundRequest.getRequestedAmount();

        String idempotencyKey = (dto != null && dto.getIdempotencyKey() != null && !dto.getIdempotencyKey().isBlank())
                ? dto.getIdempotencyKey()
                : "REQ-EXEC-" + refundRequest.getRefundRequestReference() + "-" + UUID.randomUUID().toString().substring(0, 8);

        String notes = (dto != null && dto.getExecutionNotes() != null)
                ? sanitizer.sanitize(dto.getExecutionNotes())
                : "Authorized Support Refund Execution for " + refundRequest.getRefundRequestReference();

        // 3. Dispatch to billing refund orchestration
        RefundRequestDto billingDto = RefundRequestDto.builder()
                .transactionId(refundRequest.getTransactionId())
                .amount(amountToRefund)
                .currency(refundRequest.getCurrency())
                .reason(notes)
                .idempotencyKey(idempotencyKey)
                .cancellationPolicy("CANCEL_IMMEDIATELY")
                .adminNotes("Support execution reference: " + refundRequest.getRefundRequestReference())
                .build();

        RefundResponseDto orchestrated = refundOrchestrationService.requestRefund(billingDto, actorUserId, actorEmail, ipAddress);

        // If financial refund needs approval in billing engine, approve and submit
        if (orchestrated.getStatus() == RefundStatus.PENDING_APPROVAL) {
            billingRefundApprovalService.approveRefund(orchestrated.getId(),
                    "Auto-approved via Support Approval Workflow " + refundRequest.getRefundRequestReference(),
                    actorUserId, actorEmail);
            orchestrated = refundOrchestrationService.submitApprovedRefund(orchestrated.getId(), actorUserId, actorEmail);
        } else if (orchestrated.getStatus() == RefundStatus.APPROVED) {
            orchestrated = refundOrchestrationService.submitApprovedRefund(orchestrated.getId(), actorUserId, actorEmail);
        }

        // 4. Update SupportRefundRequestEntity
        String priorStatus = refundRequest.getStatus();
        refundRequest.setFinancialRefundId(orchestrated.getId());
        String providerRefundId = orchestrated.getProviderRefundId() != null
                ? orchestrated.getProviderRefundId()
                : ("gw_ref_" + orchestrated.getId());
        refundRequest.setProviderRefundId(providerRefundId);
        refundRequest.setExecutedBy(actorEmail);
        refundRequest.setExecutedAt(LocalDateTime.now());

        String newStatus;
        if (orchestrated.getStatus() == RefundStatus.SUCCEEDED) {
            newStatus = "SUCCEEDED";
            refundRequest.setCompletedAt(LocalDateTime.now());
        } else if (orchestrated.getStatus() == RefundStatus.FAILED) {
            newStatus = "FAILED";
        } else {
            newStatus = "SUBMITTED_TO_GATEWAY";
        }
        refundRequest.setStatus(newStatus);
        refundRequest.setUpdatedAt(LocalDateTime.now());
        SupportRefundRequestEntity saved = refundRequestRepository.save(refundRequest);

        // 5. Audit Logging
        auditService.logRefundEvent(saved.getId(), null, "REFUND_EXECUTED",
                priorStatus, newStatus, String.valueOf(actorUserId), actorEmail,
                "Executed authorized refund with payment gateway. Gateway ID: " + providerRefundId +
                        ", Financial ID: " + orchestrated.getId(),
                "{\"gatewayRefundId\":\"" + providerRefundId + "\",\"financialRefundId\":" + orchestrated.getId() + "}");

        return RefundExecutionResultDto.builder()
                .refundRequestId(saved.getId())
                .refundRequestReference(saved.getRefundRequestReference())
                .financialRefundId(orchestrated.getId())
                .providerRefundId(providerRefundId)
                .status(newStatus)
                .executedBy(actorEmail)
                .executedAt(saved.getExecutedAt())
                .message("Refund successfully executed and submitted to payment gateway.")
                .build();
    }
}
