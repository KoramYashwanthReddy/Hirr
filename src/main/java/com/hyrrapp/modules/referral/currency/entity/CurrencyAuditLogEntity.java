package com.hyrrapp.modules.referral.currency.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_currency_audit_logs",
        indexes = {
                @Index(name = "idx_rcal_currency", columnList = "currency_code"),
                @Index(name = "idx_rcal_action", columnList = "action_type")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CurrencyAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "performed_by", nullable = false, length = 128)
    private String performedBy;

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

