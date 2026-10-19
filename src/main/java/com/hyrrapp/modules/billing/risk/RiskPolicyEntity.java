package com.hyrrapp.modules.billing.risk;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_risk_policies", indexes = {
        @Index(name = "idx_risk_policy_status", columnList = "status, enabled"),
        @Index(name = "idx_risk_policy_id", columnList = "policy_id", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false, unique = true, length = 128)
    private String policyId;

    @Column(name = "policy_name", nullable = false, length = 150)
    private String policyName;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private RiskPolicyStatus status = RiskPolicyStatus.PUBLISHED;

    @Column(nullable = false)
    @Builder.Default
    private Boolean enabled = true;

    @Column(name = "applicable_operations", nullable = false, length = 255)
    @Builder.Default
    private String applicableOperations = "ALL";

    @Column(name = "low_threshold", nullable = false)
    @Builder.Default
    private Integer lowThreshold = 25;

    @Column(name = "medium_threshold", nullable = false)
    @Builder.Default
    private Integer mediumThreshold = 50;

    @Column(name = "high_threshold", nullable = false)
    @Builder.Default
    private Integer highThreshold = 75;

    @Column(name = "rules_config_json", columnDefinition = "TEXT")
    private String rulesConfigJson;

    @Column(name = "created_by", length = 150)
    private String createdBy;

    @Column(name = "published_by", length = 150)
    private String publishedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void onPrePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    public void onPreUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
