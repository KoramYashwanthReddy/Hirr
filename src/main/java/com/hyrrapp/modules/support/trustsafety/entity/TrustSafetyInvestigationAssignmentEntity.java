package com.hyrrapp.modules.support.trustsafety.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_investigation_assignments", indexes = {
        @Index(name = "idx_tsia_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsia_new_investigator", columnList = "new_investigator_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyInvestigationAssignmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "previous_investigator_id", length = 64)
    private String previousInvestigatorId;

    @Column(name = "previous_investigator_name", length = 255)
    private String previousInvestigatorName;

    @Column(name = "new_investigator_id", length = 64)
    private String newInvestigatorId;

    @Column(name = "new_investigator_name", length = 255)
    private String newInvestigatorName;

    @Column(name = "previous_team_id", length = 64)
    private String previousTeamId;

    @Column(name = "new_team_id", length = 64)
    private String newTeamId;

    @Column(name = "assigned_by_id", nullable = false, length = 64)
    private String assignedById;

    @Column(name = "assigned_by_name", nullable = false, length = 255)
    private String assignedByName;

    @Column(name = "assignment_reason", columnDefinition = "TEXT")
    private String assignmentReason;

    @Column(name = "conflict_flagged", nullable = false)
    @Builder.Default
    private Boolean conflictFlagged = false;

    @Column(name = "conflict_override", nullable = false)
    @Builder.Default
    private Boolean conflictOverride = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}

