package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_company_relationships")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyRelationshipEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "relationship_id", nullable = false, unique = true, length = 64)
    private String relationshipId;

    @Column(name = "company_id", nullable = false, unique = true)
    private Long companyId;

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(name = "relationship_status", nullable = false, length = 32)
    @Builder.Default
    private String relationshipStatus = "ACTIVE"; // ACTIVE, AT_RISK, DORMANT, OFFBOARDED

    @Column(name = "segment", nullable = false, length = 32)
    @Builder.Default
    private String segment = "MID_MARKET"; // ENTERPRISE, MID_MARKET, SMB, STARTUP

    @Column(name = "tier", length = 32)
    @Builder.Default
    private String tier = "STANDARD"; // TIER_1, TIER_2, TIER_3, STANDARD, PREMIUM, PLATINUM

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "NORMAL"; // LOW, NORMAL, HIGH, CRITICAL

    @Column(name = "health_status", nullable = false, length = 32)
    @Builder.Default
    private String healthStatus = "HEALTHY"; // HEALTHY, NEEDS_ATTENTION, AT_RISK, CRITICAL, UNKNOWN

    @Column(name = "assigned_owner_id")
    private Long assignedOwnerId;

    @Column(name = "assigned_owner_name", length = 128)
    private String assignedOwnerName;

    @Column(name = "assigned_owner_email", length = 128)
    private String assignedOwnerEmail;

    @Column(name = "relationship_start_date")
    @Builder.Default
    private LocalDateTime relationshipStartDate = LocalDateTime.now();

    @Column(name = "last_interaction_at")
    private LocalDateTime lastInteractionAt;

    @Column(name = "next_follow_up_at")
    private LocalDateTime nextFollowUpAt;

    @Column(name = "relationship_summary", columnDefinition = "TEXT")
    private String relationshipSummary;

    @Column(name = "current_objectives_summary", columnDefinition = "TEXT")
    private String currentObjectivesSummary;

    @Column(name = "relationship_risks_summary", columnDefinition = "TEXT")
    private String relationshipRisksSummary;

    @Column(name = "internal_operational_notes", columnDefinition = "TEXT")
    private String internalOperationalNotes;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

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

