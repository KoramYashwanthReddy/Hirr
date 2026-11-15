package com.hyrrapp.modules.support.technical.verification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_resolution_verification_plans",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_srvp_plan_ref", columnNames = {"plan_reference"})
        },
        indexes = {
                @Index(name = "idx_srvp_plan_ref", columnList = "plan_reference"),
                @Index(name = "idx_srvp_resolution_id", columnList = "resolution_id"),
                @Index(name = "idx_srvp_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportVerificationPlanEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "plan_reference", nullable = false, unique = true, length = 64)
    private String planReference;

    @Column(name = "resolution_id", nullable = false)
    private Long resolutionId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "objective", columnDefinition = "TEXT")
    private String objective;

    @Column(name = "scope", columnDefinition = "TEXT")
    private String scope;

    @Column(name = "verification_method", nullable = false, length = 64)
    @Builder.Default
    private String verificationMethod = "AUTOMATED_TEST";

    @Column(name = "environment", length = 64)
    @Builder.Default
    private String environment = "STAGING";

    @Column(name = "target_version", length = 64)
    private String targetVersion;

    @Column(name = "preconditions", columnDefinition = "TEXT")
    private String preconditions;

    @Column(name = "responsible_verifier_id", length = 64)
    private String responsibleVerifierId;

    @Column(name = "responsible_verifier_name", length = 128)
    private String responsibleVerifierName;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "DRAFT";

    @Column(name = "mandatory_criteria_count")
    @Builder.Default
    private Integer mandatoryCriteriaCount = 0;

    @Column(name = "passed_criteria_count")
    @Builder.Default
    private Integer passedCriteriaCount = 0;

    @Column(name = "failed_criteria_count")
    @Builder.Default
    private Integer failedCriteriaCount = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

