package com.hyrrapp.modules.billing.contract.entity;

import com.hyrrapp.modules.billing.contract.domain.*;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "enterprise_contracts", indexes = {
        @Index(name = "idx_contract_num", columnList = "contract_number", unique = true),
        @Index(name = "idx_contract_company", columnList = "company_id"),
        @Index(name = "idx_contract_billing_account", columnList = "billing_account_id"),
        @Index(name = "idx_contract_status", columnList = "status"),
        @Index(name = "idx_contract_dates", columnList = "start_date, end_date")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnterpriseContractEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_number", nullable = false, unique = true, length = 100)
    private String contractNumber;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "contract_type", nullable = false, length = 30)
    @Builder.Default
    private ContractType contractType = ContractType.NEW;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private ContractStatus status = ContractStatus.DRAFT;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "start_date", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDateTime endDate;

    @Column(name = "renewal_date")
    private LocalDateTime renewalDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "renewal_policy", nullable = false, length = 30)
    @Builder.Default
    private ContractRenewalPolicy renewalPolicy = ContractRenewalPolicy.MANUAL_RENEW;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_terms", nullable = false, length = 30)
    @Builder.Default
    private ContractPaymentTerms paymentTerms = ContractPaymentTerms.NET_30;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_interval", nullable = false, length = 30)
    @Builder.Default
    private BillingInterval billingInterval = BillingInterval.ANNUAL;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "plan_version_id")
    private Long planVersionId;

    @Column(name = "custom_plan_name", length = 150)
    private String customPlanName;

    @Column(name = "committed_seats", nullable = false)
    @Builder.Default
    private Integer committedSeats = 1;

    @Column(name = "additional_seat_price", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal additionalSeatPrice = BigDecimal.ZERO;

    @Column(name = "negotiated_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal negotiatedPrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 30)
    @Builder.Default
    private ContractDiscountType discountType = ContractDiscountType.NONE;

    @Column(name = "discount_value", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal discountValue = BigDecimal.ZERO;

    @Column(name = "minimum_financial_commitment", precision = 12, scale = 2)
    private BigDecimal minimumFinancialCommitment;

    @Column(name = "overage_terms_json", columnDefinition = "TEXT")
    private String overageTermsJson;

    @Column(name = "tax_config_json", columnDefinition = "TEXT")
    private String taxConfigJson;

    @Column(name = "contract_owner_email", length = 150)
    private String contractOwnerEmail;

    @Column(name = "sales_rep_email", length = 150)
    private String salesRepEmail;

    @Column(name = "finance_reviewer_email", length = 150)
    private String financeReviewerEmail;

    @Column(name = "internal_notes", columnDefinition = "TEXT")
    private String internalNotes;

    @Column(name = "current_version_number", nullable = false)
    @Builder.Default
    private Integer currentVersionNumber = 1;

    @Column(name = "active_version_id")
    private Long activeVersionId;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approved_by_user_id")
    private Long approvedByUserId;

    @Column(name = "approved_by_email", length = 150)
    private String approvedByEmail;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "suspended_at")
    private LocalDateTime suspendedAt;

    @Column(name = "terminated_at")
    private LocalDateTime terminatedAt;

    @Column(name = "termination_reason", length = 1000)
    private String terminationReason;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_by_email", length = 150)
    private String createdByEmail;

    @Column(name = "updated_by_email", length = 150)
    private String updatedByEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
