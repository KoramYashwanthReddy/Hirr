package com.hyrrapp.modules.billing.contract.entity;

import com.hyrrapp.modules.billing.contract.domain.ContractDiscountType;
import com.hyrrapp.modules.billing.contract.domain.ContractVersionStatus;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "enterprise_contract_versions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_contract_version", columnNames = {"contract_id", "version_number"})
}, indexes = {
        @Index(name = "idx_contract_version_contract_id", columnList = "contract_id"),
        @Index(name = "idx_contract_version_status", columnList = "status"),
        @Index(name = "idx_contract_version_dates", columnList = "effective_start_date, effective_end_date")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_id", nullable = false)
    private Long contractId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private ContractVersionStatus status = ContractVersionStatus.DRAFT;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "plan_version_id")
    private Long planVersionId;

    @Column(name = "custom_plan_name", length = 150)
    private String customPlanName;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_interval", nullable = false, length = 30)
    @Builder.Default
    private BillingInterval billingInterval = BillingInterval.ANNUAL;

    @Column(name = "negotiated_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal negotiatedPrice;

    @Column(name = "committed_seats", nullable = false)
    @Builder.Default
    private Integer committedSeats = 1;

    @Column(name = "additional_seat_price", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal additionalSeatPrice = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 30)
    @Builder.Default
    private ContractDiscountType discountType = ContractDiscountType.NONE;

    @Column(name = "discount_value", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal discountValue = BigDecimal.ZERO;

    @Column(name = "effective_start_date", nullable = false)
    private LocalDateTime effectiveStartDate;

    @Column(name = "effective_end_date", nullable = false)
    private LocalDateTime effectiveEndDate;

    @Column(name = "change_reason", length = 500)
    private String changeReason;

    @Column(name = "previous_version_id")
    private Long previousVersionId;

    @Column(name = "approved_by_user_id")
    private Long approvedByUserId;

    @Column(name = "approved_by_email", length = 150)
    private String approvedByEmail;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_by_email", length = 150)
    private String createdByEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
