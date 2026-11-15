package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_billing_refund_inquiries",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sbrfi_ref", columnNames = {"inquiry_reference"})
        },
        indexes = {
                @Index(name = "idx_sbrfi_case_id", columnList = "case_id"),
                @Index(name = "idx_sbrfi_tx_id", columnList = "transaction_id"),
                @Index(name = "idx_sbrfi_status", columnList = "inquiry_status"),
                @Index(name = "idx_sbrfi_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBillingRefundInquiryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "inquiry_reference", nullable = false, unique = true, length = 64)
    private String inquiryReference;

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "transaction_no", length = 100)
    private String transactionNo;

    @Column(name = "requested_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal requestedAmount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "refund_reason", nullable = false, length = 255)
    private String refundReason;

    @Column(name = "customer_justification", columnDefinition = "TEXT")
    private String customerJustification;

    @Column(name = "inquiry_status", nullable = false, length = 40)
    @Builder.Default
    private String inquiryStatus = "SUBMITTED";

    @Column(name = "eligibility_check_passed")
    @Builder.Default
    private Boolean eligibilityCheckPassed = true;

    @Column(name = "eligibility_notes", columnDefinition = "TEXT")
    private String eligibilityNotes;

    @Column(name = "financial_escalation_reference", length = 64)
    private String financialEscalationReference;

    @Column(name = "financial_approver_id", length = 64)
    private String financialApproverId;

    @Column(name = "financial_approver_name", length = 255)
    private String financialApproverName;

    @Column(name = "billing_refund_id")
    private Long billingRefundId;

    @Column(name = "billing_refund_no", length = 100)
    private String billingRefundNo;

    @Column(name = "created_by_id", nullable = false, length = 64)
    private String createdById;

    @Column(name = "created_by_name", nullable = false, length = 255)
    private String createdByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

