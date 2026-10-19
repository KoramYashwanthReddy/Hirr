package com.hyrrapp.modules.billing.capability;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_feature_audit_events",
        indexes = {
                @Index(name = "idx_feat_audit_key", columnList = "feature_key, created_at DESC"),
                @Index(name = "idx_feat_audit_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingFeatureAuditEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feature_key", nullable = false, length = 100)
    private String featureKey;

    @Column(name = "action", nullable = false, length = 50)
    private String action; // CREATE, UPDATE, DELETE, PUBLISH, EMERGENCY_DISABLE

    @Column(name = "target_type", nullable = false, length = 50)
    private String targetType; // PLAN_CAPABILITY, FEATURE_FLAG, DEPENDENCY

    @Column(name = "target_id", length = 100)
    private String targetId;

    @Column(name = "actor_email", nullable = false, length = 150)
    private String actorEmail;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "previous_state_json", columnDefinition = "TEXT")
    private String previousStateJson;

    @Column(name = "new_state_json", columnDefinition = "TEXT")
    private String newStateJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
