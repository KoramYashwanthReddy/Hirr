package com.hyrrapp.modules.referral.funding.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_referral_funding_idempotency",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_comp_rf_idem_key", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_comp_rf_idem_key", columnList = "idempotency_key"),
                @Index(name = "idx_comp_rf_idem_comp", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyReferralFundingIdempotencyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "transaction_reference", length = 64)
    private String transactionReference;

    @Column(name = "request_hash", length = 128)
    private String requestHash;

    @Column(name = "response_payload", columnDefinition = "TEXT")
    private String responsePayload;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;
}

