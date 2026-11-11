package com.hyrrapp.modules.velocity.entity;

import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityPolicyScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_velocity_events",
        indexes = {
                @Index(name = "idx_ref_vel_evt_ref", columnList = "event_reference", unique = true),
                @Index(name = "idx_ref_vel_evt_actor", columnList = "actor_id"),
                @Index(name = "idx_ref_vel_evt_company", columnList = "company_id"),
                @Index(name = "idx_ref_vel_evt_act_type", columnList = "activity_type"),
                @Index(name = "idx_ref_vel_evt_key", columnList = "rate_limit_key"),
                @Index(name = "idx_ref_vel_evt_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralVelocityEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_reference", nullable = false, unique = true, length = 64)
    private String eventReference;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false, length = 64)
    private VelocityActivityType activityType;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 64)
    private VelocityPolicyScope scope;

    @Column(name = "actor_id", length = 100)
    private String actorId;

    @Column(name = "resource_id", length = 100)
    private String resourceId;

    @Column(name = "rate_limit_key", nullable = false, length = 255)
    private String rateLimitKey;

    @Column(name = "observed_count", nullable = false)
    private Integer observedCount;

    @Column(name = "max_limit", nullable = false)
    private Integer maxLimit;

    @Column(name = "window_seconds", nullable = false)
    private Integer windowSeconds;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_taken", nullable = false, length = 64)
    private VelocityEnforcementAction actionTaken;

    @Column(name = "blocked_until")
    private LocalDateTime blockedUntil;

    @Column(name = "decision_reason", columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}

