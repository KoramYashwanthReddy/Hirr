package com.hyrrapp.modules.support.incident.impact.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "incident_response_requests",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_irr_reference", columnNames = {"request_reference"})
        },
        indexes = {
                @Index(name = "idx_irr_reference", columnList = "request_reference"),
                @Index(name = "idx_irr_incident_id", columnList = "incident_id"),
                @Index(name = "idx_irr_dept_part_id", columnList = "department_participation_id"),
                @Index(name = "idx_irr_status", columnList = "status"),
                @Index(name = "idx_irr_priority", columnList = "priority")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentResponseRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_reference", nullable = false, unique = true, length = 64)
    private String requestReference;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "department_participation_id")
    private Long departmentParticipationId;

    @Column(name = "department_name", nullable = false, length = 128)
    private String departmentName;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "P2_HIGH";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "requesting_user_id", nullable = false, length = 64)
    private String requestingUserId;

    @Column(name = "requesting_user_name", nullable = false, length = 255)
    private String requestingUserName;

    @Column(name = "assigned_to_id", length = 64)
    private String assignedToId;

    @Column(name = "assigned_to_name", length = 255)
    private String assignedToName;

    @Column(name = "assigned_to_email", length = 255)
    private String assignedToEmail;

    @Column(name = "blocker_reason", columnDefinition = "TEXT")
    private String blockerReason;

    @Column(name = "response_summary", columnDefinition = "TEXT")
    private String responseSummary;

    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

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

