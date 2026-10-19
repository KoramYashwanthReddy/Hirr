package com.hyrrapp.modules.billing.quota;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_quota_reservations", uniqueConstraints = {
        @UniqueConstraint(name = "uq_quota_reservation_key", columnNames = {"billing_account_id", "metric_key", "reservation_key"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotaReservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "metric_key", nullable = false, length = 100)
    private String metricKey;

    @Column(name = "reservation_key", nullable = false, length = 200)
    private String reservationKey;

    @Column(name = "reserved_quantity", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal reservedQuantity = BigDecimal.valueOf(1.0000);

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private QuotaReservationStatus status = QuotaReservationStatus.RESERVED;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "committed_at")
    private LocalDateTime committedAt;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "release_reason", length = 500)
    private String releaseReason;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    public boolean isExpired(LocalDateTime now) {
        return status == QuotaReservationStatus.RESERVED && expiresAt != null && expiresAt.isBefore(now);
    }
}
