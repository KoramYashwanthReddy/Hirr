package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.CreditReservationState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_reservations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hirr_cred_res_ref", columnNames = {"reservation_reference"}),
                @UniqueConstraint(name = "uk_hirr_cred_res_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_hirr_cred_res_acct_state", columnList = "account_position_id, reservation_state"),
                @Index(name = "idx_hirr_cred_res_comp_state", columnList = "company_id, reservation_state"),
                @Index(name = "idx_hirr_cred_res_user_state", columnList = "owner_user_id, reservation_state"),
                @Index(name = "idx_hirr_cred_res_biz_op", columnList = "business_operation_type, business_operation_reference")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditReservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_reference", nullable = false, length = 64)
    private String reservationReference;

    @Column(name = "account_position_id", nullable = false)
    private Long accountPositionId;

    @Column(name = "wallet_reference", nullable = false, length = 64)
    private String walletReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    private HirrCreditAccountType accountType;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "reserved_credit_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal reservedCreditAmount;

    @Column(name = "consumed_credit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal consumedCreditAmount = BigDecimal.ZERO;

    @Column(name = "released_credit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal releasedCreditAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "reservation_state", nullable = false, length = 32)
    @Builder.Default
    private CreditReservationState reservationState = CreditReservationState.RESERVED;

    @Enumerated(EnumType.STRING)
    @Column(name = "feature_type", length = 64)
    private RedeemableFeatureType featureType;

    @Column(name = "business_operation_type", nullable = false, length = 64)
    private String businessOperationType;

    @Column(name = "business_operation_reference", length = 128)
    private String businessOperationReference;

    @Column(name = "reservation_notes", columnDefinition = "TEXT")
    private String reservationNotes;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "reservation_tx_reference", length = 64)
    private String reservationTxReference;

    @Column(name = "consumption_tx_reference", length = 64)
    private String consumptionTxReference;

    @Column(name = "release_tx_reference", length = 64)
    private String releaseTxReference;

    @Column(name = "pricing_decision_reference", length = 64)
    private String pricingDecisionReference;

    @Column(name = "pricing_policy_code", length = 64)
    private String pricingPolicyCode;

    @Column(name = "pricing_policy_version")
    private Integer pricingPolicyVersion;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public BigDecimal getRemainingReservedAmount() {
        BigDecimal consumed = consumedCreditAmount != null ? consumedCreditAmount : BigDecimal.ZERO;
        BigDecimal released = releasedCreditAmount != null ? releasedCreditAmount : BigDecimal.ZERO;
        return reservedCreditAmount.subtract(consumed).subtract(released).max(BigDecimal.ZERO);
    }
}

