package com.hyrrapp.modules.support.incident.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "major_incidents",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_mi_reference", columnNames = {"incident_reference"})
        },
        indexes = {
                @Index(name = "idx_mi_reference", columnList = "incident_reference"),
                @Index(name = "idx_mi_status", columnList = "status"),
                @Index(name = "idx_mi_severity", columnList = "severity"),
                @Index(name = "idx_mi_priority", columnList = "priority"),
                @Index(name = "idx_mi_category", columnList = "category"),
                @Index(name = "idx_mi_commander", columnList = "incident_commander_id"),
                @Index(name = "idx_mi_declared_at", columnList = "declared_at DESC"),
                @Index(name = "idx_mi_updated_at", columnList = "updated_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_reference", nullable = false, unique = true, length = 64)
    private String incidentReference;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "summary", length = 1000)
    private String summary;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "category", nullable = false, length = 64)
    @Builder.Default
    private String category = "SERVICE_OUTAGE";

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "SEV2";

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "P2_HIGH";

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "DECLARED";

    @Column(name = "severity_justification", nullable = false, columnDefinition = "TEXT")
    private String severityJustification;

    @Column(name = "declared_at", nullable = false)
    @Builder.Default
    private LocalDateTime declaredAt = LocalDateTime.now();

    @Column(name = "declared_by_id", nullable = false, length = 64)
    private String declaredById;

    @Column(name = "declared_by_name", nullable = false, length = 255)
    private String declaredByName;

    @Column(name = "declared_by_email", length = 255)
    private String declaredByEmail;

    @Column(name = "declared_by_role", length = 64)
    private String declaredByRole;

    @Column(name = "incident_commander_id", length = 64)
    private String incidentCommanderId;

    @Column(name = "incident_commander_name", length = 255)
    private String incidentCommanderName;

    @Column(name = "incident_commander_email", length = 255)
    private String incidentCommanderEmail;

    @Column(name = "incident_commander_assigned_at")
    private LocalDateTime incidentCommanderAssignedAt;

    @Column(name = "originating_case_id", length = 64)
    private String originatingCaseId;

    @Column(name = "originating_case_reference", length = 64)
    private String originatingCaseReference;

    @Column(name = "affected_service", length = 128)
    private String affectedService;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "resolution_type", length = 64)
    private String resolutionType;

    @Column(name = "resolved_by_id", length = 64)
    private String resolvedById;

    @Column(name = "resolved_by_name", length = 255)
    private String resolvedByName;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "closure_notes", columnDefinition = "TEXT")
    private String closureNotes;

    @Column(name = "closed_by_id", length = 64)
    private String closedById;

    @Column(name = "closed_by_name", length = 255)
    private String closedByName;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "cancelled_by_id", length = 64)
    private String cancelledById;

    @Column(name = "cancelled_by_name", length = 255)
    private String cancelledByName;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

