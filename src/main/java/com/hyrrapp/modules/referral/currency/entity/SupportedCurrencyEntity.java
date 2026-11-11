package com.hyrrapp.modules.referral.currency.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_supported_currencies",
        indexes = {
                @Index(name = "idx_rsc_operational", columnList = "is_operational, is_active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportedCurrencyEntity {

    @Id
    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "currency_name", nullable = false, length = 100)
    private String currencyName;

    @Column(name = "currency_symbol", nullable = false, length = 10)
    private String currencySymbol;

    @Column(name = "minor_unit_precision", nullable = false)
    private Integer minorUnitPrecision;

    @Column(name = "is_operational", nullable = false)
    @Builder.Default
    private Boolean isOperational = true;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (isOperational == null) isOperational = true;
        if (isActive == null) isActive = true;
        if (currencyCode != null) currencyCode = currencyCode.trim().toUpperCase();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
        if (currencyCode != null) currencyCode = currencyCode.trim().toUpperCase();
    }
}

