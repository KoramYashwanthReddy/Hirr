package com.hyrrapp.modules.support.workload.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_routing_policies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_srp_policy_id", columnNames = {"policy_id"}),
                @UniqueConstraint(name = "uk_srp_name_scope", columnNames = {"name", "scope_type", "scope_id"})
        },
        indexes = {
                @Index(name = "idx_srp_policy_id", columnList = "policy_id"),
                @Index(name = "idx_srp_dept_queue", columnList = "department_id, queue_id"),
                @Index(name = "idx_srp_active", columnList = "active"),
                @Index(name = "idx_srp_scope", columnList = "scope_type, scope_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRoutingPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false, unique = true, length = 64)
    private String policyId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "department_id", length = 64)
    private String departmentId;

    @Column(name = "queue_id", length = 64)
    private String queueId;

    @Column(name = "required_skills", length = 512)
    private String requiredSkills; // Comma-separated list of skill codes

    @Column(name = "minimum_proficiency", nullable = false, length = 32)
    @Builder.Default
    private String minimumProficiency = "INTERMEDIATE";

    @Column(name = "max_utilization_threshold", nullable = false)
    @Builder.Default
    private int maxUtilizationThreshold = 85;

    @Column(name = "match_urgency_priority", nullable = false)
    @Builder.Default
    private boolean matchUrgencyPriority = true;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "scope_type", nullable = false, length = 32)
    @Builder.Default
    private String scopeType = "GLOBAL";

    @Column(name = "scope_id", length = 128)
    private String scopeId;

    @Column(name = "created_by", nullable = false, length = 128)
    @Builder.Default
    private String createdBy = "SYSTEM_BOOTSTRAP";

    @Column(name = "updated_by", nullable = false, length = 128)
    @Builder.Default
    private String updatedBy = "SYSTEM_BOOTSTRAP";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

