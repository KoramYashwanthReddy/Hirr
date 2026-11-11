package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ReferralConfigCategory;
import com.hyrrapp.modules.referral.model.ReferralConfigScope;
import com.hyrrapp.modules.referral.model.ReferralConfigValueType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistence entity for Module 08: Referral Configuration Management & Feature Flag Framework.
 * Stores persisted PLATFORM defaults/overrides and COMPANY-scoped configuration overrides
 * with optimistic locking (@Version).
 */
@Entity
@Table(name = "referral_configurations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralConfigurationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_key", nullable = false, length = 120)
    private String configKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "config_scope", nullable = false, length = 32)
    private ReferralConfigScope configScope;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 60)
    private ReferralConfigCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", nullable = false, length = 32)
    private ReferralConfigValueType valueType;

    @Column(name = "config_value", nullable = false, columnDefinition = "TEXT")
    private String configValue;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 1L;

    @Column(name = "change_reason", length = 500)
    private String changeReason;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Column(name = "updated_by_display", length = 160)
    private String updatedByDisplay;

    @Column(name = "effective_at", nullable = false)
    private LocalDateTime effectiveAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.effectiveAt == null) {
            this.effectiveAt = now;
        }
        if (this.version == null) {
            this.version = 1L;
        }
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.effectiveAt == null) {
            this.effectiveAt = this.updatedAt;
        }
    }
}

