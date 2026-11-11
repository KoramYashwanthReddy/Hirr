package com.hyrrapp.modules.fraudqueue.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_queue_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudQueuePolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, unique = true, length = 64)
    private String policyCode;

    @Column(name = "policy_name", nullable = false, length = 255)
    private String policyName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "min_risk_score_threshold", nullable = false)
    @Builder.Default
    private Integer minRiskScoreThreshold = 65;

    @Column(name = "require_dual_control_enforcement", nullable = false)
    @Builder.Default
    private Boolean requireDualControlEnforcement = true;

    @Column(name = "auto_case_creation_enabled", nullable = false)
    @Builder.Default
    private Boolean autoCaseCreationEnabled = true;

    @Column(name = "priority_level", nullable = false, length = 32)
    @Builder.Default
    private String priorityLevel = "MEDIUM";

    @Column(name = "sla_hours", nullable = false)
    @Builder.Default
    private Integer slaHours = 48;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

