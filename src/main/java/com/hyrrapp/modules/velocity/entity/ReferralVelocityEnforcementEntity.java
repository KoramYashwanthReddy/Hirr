package com.hyrrapp.modules.velocity.entity;

import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_velocity_enforcements",
        indexes = {
                @Index(name = "idx_ref_vel_enf_ref", columnList = "enforcement_reference", unique = true),
                @Index(name = "idx_ref_vel_enf_actor", columnList = "actor_id"),
                @Index(name = "idx_ref_vel_enf_key", columnList = "rate_limit_key"),
                @Index(name = "idx_ref_vel_enf_active", columnList = "active"),
                @Index(name = "idx_ref_vel_enf_until", columnList = "blocked_until"),
                @Index(name = "idx_ref_vel_enf_company", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralVelocityEnforcementEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enforcement_reference", nullable = false, unique = true, length = 64)
    private String enforcementReference;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false, length = 64)
    private VelocityActivityType activityType;

    @Column(name = "actor_id", nullable = false, length = 100)
    private String actorId;

    @Column(name = "resource_id", length = 100)
    private String resourceId;

    @Column(name = "rate_limit_key", nullable = false, length = 255)
    private String rateLimitKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 64)
    private VelocityEnforcementAction action;

    @Column(name = "blocked_at", nullable = false)
    private LocalDateTime blockedAt;

    @Column(name = "blocked_until", nullable = false)
    private LocalDateTime blockedUntil;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "released_by", length = 100)
    private String releasedBy;

    @Column(name = "release_reason", columnDefinition = "TEXT")
    private String releaseReason;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (blockedAt == null) {
            blockedAt = LocalDateTime.now();
        }
        if (active == null) {
            active = true;
        }
    }
}

