package com.hyrrapp.modules.billing.refund.dto;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.RefundApprovalStatus;
import com.hyrrapp.modules.billing.entity.RefundStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundResponseDto {
    private Long id;
    private String refundNo;
    private Long transactionId;
    private String transactionNo;
    private Long billingAccountId;
    private Long subscriptionId;
    private Long invoiceId;
    private Long customerId;
    private PlanAudience customerType;
    private String customerName;
    private String customerEmail;
    private BigDecimal amount;
    private BigDecimal requestedAmount;
    private BigDecimal refundedAmount;
    private String currency;
    private String providerRefundId;
    private String providerReference;
    private String reason;
    private RefundStatus status;
    private String cancellationPolicy;
    private String adminNotes;
    private String failureReason;
    private String failureCategory;
    private String idempotencyKey;
    private RefundApprovalStatus approvalStatus;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private String rejectedBy;
    private LocalDateTime rejectedAt;
    private String rejectionReason;
    private String reconciliationStatus;
    private String reconciliationNotes;
    private Long requestedByUserId;
    private String initiatedBy;
    private String processedBy;
    private LocalDateTime requestedAt;
    private LocalDateTime processedAt;
    private LocalDateTime completedAt;
    private Long version;
    private LocalDateTime createdAt;
}
