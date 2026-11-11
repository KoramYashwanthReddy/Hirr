package com.hyrrapp.modules.velocity.entity;

import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementMode;
import com.hyrrapp.modules.velocity.model.VelocityPolicyScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_velocity_policies",
        indexes = {
                @Index(name = "idx_ref_vel_pol_activity", columnList = "activity_type"),
                @Index(name = "idx_ref_vel_pol_scope", columnList = "scope"),
                @Index(name = "idx_ref_vel_pol_company", columnList = "company_id"),
                @Index(name = "idx_ref_vel_pol_active", columnList = "active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralVelocityPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, unique = true, length = 100)
    private String policyCode;

    @Column(name = "policy_name", nullable = false)
    private String policyName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false, length = 64)
    private VelocityActivityType activityType;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 64)
    private VelocityPolicyScope scope;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "max_operations", nullable = false)
    private Integer maxOperations;

    @Column(name = "window_seconds", nullable = false)
    private Integer windowSeconds;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 64)
    @Builder.Default
    private VelocityEnforcementAction action = VelocityEnforcementAction.THROTTLE;

    @Column(name = "block_duration_seconds")
    @Builder.Default
    private Integer blockDurationSeconds = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "enforcement_mode", nullable = false, length = 32)
    @Builder.Default
    private VelocityEnforcementMode enforcementMode = VelocityEnforcementMode.ENFORCE;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (active == null) {
            active = true;
        }
        if (action == null) {
            action = VelocityEnforcementAction.THROTTLE;
        }
        if (enforcementMode == null) {
            enforcementMode = VelocityEnforcementMode.ENFORCE;
        }
        if (blockDurationSeconds == null) {
            blockDurationSeconds = 0;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

