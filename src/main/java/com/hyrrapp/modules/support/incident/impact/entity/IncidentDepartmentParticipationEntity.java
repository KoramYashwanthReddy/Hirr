package com.hyrrapp.modules.support.incident.impact.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "incident_department_participations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_idp_incident_dept", columnNames = {"incident_id", "department_name"})
        },
        indexes = {
                @Index(name = "idx_idp_incident_id", columnList = "incident_id"),
                @Index(name = "idx_idp_status", columnList = "status"),
                @Index(name = "idx_idp_dept_name", columnList = "department_name")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentDepartmentParticipationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "department_id", length = 64)
    private String departmentId;

    @Column(name = "department_name", nullable = false, length = 128)
    private String departmentName;

    @Column(name = "coordinator_id", length = 64)
    private String coordinatorId;

    @Column(name = "coordinator_name", length = 255)
    private String coordinatorName;

    @Column(name = "coordinator_email", length = 255)
    private String coordinatorEmail;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "REQUESTED";

    @Column(name = "assigned_responsibilities", nullable = false, columnDefinition = "TEXT")
    private String assignedResponsibilities;

    @Column(name = "requested_contribution", columnDefinition = "TEXT")
    private String requestedContribution;

    @Column(name = "requested_by_id", nullable = false, length = 64)
    private String requestedById;

    @Column(name = "requested_by_name", nullable = false, length = 255)
    private String requestedByName;

    @Column(name = "internal_notes", columnDefinition = "TEXT")
    private String internalNotes;

    @CreationTimestamp
    @Column(name = "requested_at", nullable = false, updatable = false)
    private LocalDateTime requestedAt;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

