package com.hyrrapp.notification.enforcement;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 28: Durable Usage Reservation Entity.
 * Tracks two-phase reservation and confirmation of quota units with idempotency protection.
 */
@Entity
@Table(
        name = "notification_usage_reservations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_notif_usage_res_id",
                        columnNames = {"reservation_id"}
                ),
                @UniqueConstraint(
                        name = "uk_notif_usage_res_tenant_idemp",
                        columnNames = {"tenant_id", "feature_key", "idempotency_key"}
                )
        },
        indexes = {
                @Index(name = "idx_notif_usage_res_status_exp", columnList = "status, expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationUsageReservation {

    public enum ReservationStatus {
        RESERVED,
        COMMITTED,
        RELEASED,
        EXPIRED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id", nullable = false, length = 64, unique = true)
    private String reservationId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "feature_key", nullable = false, length = 64)
    private String featureKey;

    @Column(name = "idempotency_key", length = 255)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ReservationStatus status;

    @Column(name = "units", nullable = false)
    @Builder.Default
    private int units = 1;

    @Column(name = "reserved_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime reservedAt = LocalDateTime.now();

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolution_reason", length = 255)
    private String resolutionReason;
}

