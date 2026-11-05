package com.hyrrapp.modules.billing.enforcement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "recruitment_quota_reservations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_recruitment_reservation_id", columnNames = {"reservation_id"}),
                @UniqueConstraint(name = "uk_recruitment_reservation_company_idempotency", columnNames = {"company_id", "idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_quota_res_company_feat", columnList = "company_id, feature_key"),
                @Index(name = "idx_quota_res_status_expires", columnList = "status, expires_at"),
                @Index(name = "idx_quota_res_idempotency", columnList = "idempotency_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentQuotaReservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id", nullable = false, length = 64)
    private String reservationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "feature_key", nullable = false, length = 100)
    private String featureKey;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "quantity", nullable = false)
    private Long quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private RecruitmentReservationStatus status;

    @Column(name = "period_id")
    private Long periodId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "committed_at")
    private Instant committedAt;

    @Column(name = "released_at")
    private Instant releasedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (status == null) {
            status = RecruitmentReservationStatus.RESERVED;
        }
        if (quantity == null) {
            quantity = 1L;
        }
    }
}

