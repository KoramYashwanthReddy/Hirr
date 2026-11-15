package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_relationship_risks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RelationshipRiskEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "risk_id", nullable = false, unique = true, length = 64)
    private String riskId;

    @Column(name = "relationship_id", nullable = false, length = 64)
    private String relationshipId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "risk_category", nullable = false, length = 64)
    private String riskCategory; // ADOPTION_CONCERN, SUPPORT_EXPERIENCE, COMMUNICATION_GAP, SUBSCRIPTION_CONTINUITY, RELATIONSHIP_ENGAGEMENT, OTHER

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM"; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "OPEN"; // OPEN, IN_PROGRESS, MITIGATED, RESOLVED, ACCEPTED

    @Column(name = "assigned_owner_id")
    private Long assignedOwnerId;

    @Column(name = "assigned_owner_name", length = 128)
    private String assignedOwnerName;

    @Column(name = "identified_date", nullable = false)
    @Builder.Default
    private LocalDateTime identifiedDate = LocalDateTime.now();

    @Column(name = "target_resolution_date")
    private LocalDateTime targetResolutionDate;

    @Column(name = "mitigation_plan", columnDefinition = "TEXT")
    private String mitigationPlan;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "created_by_id", nullable = false)
    private Long createdById;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

