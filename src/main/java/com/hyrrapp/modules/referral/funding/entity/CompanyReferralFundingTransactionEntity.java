package com.hyrrapp.modules.referral.funding.entity;

import com.hyrrapp.modules.referral.funding.enums.FundingMethod;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionStatus;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_referral_funding_transactions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_comp_rft_ref", columnNames = {"transaction_reference"}),
                @UniqueConstraint(name = "uk_comp_rft_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_comp_rft_company", columnList = "company_id, created_at"),
                @Index(name = "idx_comp_rft_account", columnList = "funding_account_id, status"),
                @Index(name = "idx_comp_rft_gateway_order", columnList = "gateway_order_id"),
                @Index(name = "idx_comp_rft_gateway_pay", columnList = "gateway_payment_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyReferralFundingTransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_reference", nullable = false, length = 64)
    private String transactionReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "funding_account_id", nullable = false)
    private CompanyReferralFundingAccountEntity fundingAccount;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 32)
    @Builder.Default
    private FundingTransactionType transactionType = FundingTransactionType.DEPOSIT;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private FundingTransactionStatus status = FundingTransactionStatus.INITIATED;

    @Column(name = "amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "funding_method", nullable = false, length = 32)
    @Builder.Default
    private FundingMethod fundingMethod = FundingMethod.GATEWAY_CHECKOUT;

    @Column(name = "payment_gateway_provider", length = 32)
    private String paymentGatewayProvider;

    @Column(name = "gateway_order_id", length = 128)
    private String gatewayOrderId;

    @Column(name = "gateway_payment_id", length = 128)
    private String gatewayPaymentId;

    @Column(name = "gateway_signature", length = 256)
    private String gatewaySignature;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "failure_reason", length = 256)
    private String failureReason;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "initiated_by_user_id", nullable = false)
    private Long initiatedByUserId;

    @Column(name = "verified_by_user_id")
    private Long verifiedByUserId;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

