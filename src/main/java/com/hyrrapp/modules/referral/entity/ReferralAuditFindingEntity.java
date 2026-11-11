package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ReferralFindingSeverity;
import com.hyrrapp.modules.referral.model.ReferralFindingStatus;
import com.hyrrapp.modules.referral.model.ReferralIntegrationCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_audit_findings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralAuditFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_code", nullable = false, unique = true, length = 50)
    private String findingCode;

    @Column(nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ReferralIntegrationCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReferralFindingSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ReferralFindingStatus status = ReferralFindingStatus.OPEN;

    @Column(name = "affected_component", nullable = false, length = 150)
    private String affectedComponent;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "supporting_evidence", columnDefinition = "TEXT")
    private String supportingEvidence;

    @Column(name = "remediation_plan", columnDefinition = "TEXT")
    private String remediationPlan;

    @Column(name = "assigned_owner", length = 100)
    private String assignedOwner;

    @Column(name = "verified_by", length = 100)
    private String verifiedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

