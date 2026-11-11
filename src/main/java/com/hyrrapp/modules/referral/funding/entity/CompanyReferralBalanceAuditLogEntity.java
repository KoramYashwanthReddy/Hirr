package com.hyrrapp.modules.referral.funding.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_referral_balance_audit_logs",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_comp_rf_audit_uuid", columnNames = {"audit_uuid"})
        },
        indexes = {
                @Index(name = "idx_comp_rf_audit_acct", columnList = "funding_account_id, created_at"),
                @Index(name = "idx_comp_rf_audit_comp", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyReferralBalanceAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_uuid", nullable = false, length = 64)
    private String auditUuid;

    @Column(name = "funding_account_id", nullable = false)
    private Long fundingAccountId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "previous_total_funded", nullable = false, precision = 16, scale = 2)
    private BigDecimal previousTotalFunded;

    @Column(name = "new_total_funded", nullable = false, precision = 16, scale = 2)
    private BigDecimal newTotalFunded;

    @Column(name = "previous_available", nullable = false, precision = 16, scale = 2)
    private BigDecimal previousAvailable;

    @Column(name = "new_available", nullable = false, precision = 16, scale = 2)
    private BigDecimal newAvailable;

    @Column(name = "previous_reserved", nullable = false, precision = 16, scale = 2)
    private BigDecimal previousReserved;

    @Column(name = "new_reserved", nullable = false, precision = 16, scale = 2)
    private BigDecimal newReserved;

    @Column(name = "delta_amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal deltaAmount;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "actor_email")
    private String actorEmail;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

