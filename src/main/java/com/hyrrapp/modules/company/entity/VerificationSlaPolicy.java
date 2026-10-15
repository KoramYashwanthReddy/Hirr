package com.hyrrapp.modules.company.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "verification_sla_policies",
        indexes = {
                @Index(name = "idx_sla_policy_key", columnList = "policy_key", unique = true),
                @Index(name = "idx_sla_policy_priority", columnList = "target_priority"),
                @Index(name = "idx_sla_policy_active", columnList = "is_active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationSlaPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_key", nullable = false, unique = true, length = 64)
    private String policyKey;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "target_priority", nullable = false, length = 30)
    @Builder.Default
    private String targetPriority = "DEFAULT";

    @Column(name = "target_duration_hours", nullable = false)
    @Builder.Default
    private int targetDurationHours = 48;

    @Enumerated(EnumType.STRING)
    @Column(name = "duration_type", nullable = false, length = 30)
    @Builder.Default
    private VerificationSlaDurationType durationType = VerificationSlaDurationType.CALENDAR_HOURS;

    @Column(name = "reminder_threshold_hours", nullable = false)
    @Builder.Default
    private int reminderThresholdHours = 12;

    @Column(name = "escalation_threshold_hours", nullable = false)
    @Builder.Default
    private int escalationThresholdHours = 0;

    @Column(name = "escalation_action", length = 100)
    @Builder.Default
    private String escalationAction = "NOTIFY_REVIEWER_AND_LEAD";

    @Column(name = "business_hours_start", nullable = false)
    @Builder.Default
    private int businessHoursStart = 9;

    @Column(name = "business_hours_end", nullable = false)
    @Builder.Default
    private int businessHoursEnd = 18;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
