package com.hyrrapp.modules.support.incident.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "major_incident_tasks",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_mit_reference", columnNames = {"task_reference"})
        },
        indexes = {
                @Index(name = "idx_mit_incident_id", columnList = "incident_id"),
                @Index(name = "idx_mit_status", columnList = "status"),
                @Index(name = "idx_mit_assigned_to", columnList = "assigned_to_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentTaskEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_reference", nullable = false, unique = true, length = 64)
    private String taskReference;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "MEDIUM";

    @Column(name = "assigned_to_id", length = 64)
    private String assignedToId;

    @Column(name = "assigned_to_name", length = 255)
    private String assignedToName;

    @Column(name = "assigned_team", length = 128)
    private String assignedTeam;

    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(name = "completion_notes", columnDefinition = "TEXT")
    private String completionNotes;

    @Column(name = "created_by_id", nullable = false, length = 64)
    private String createdById;

    @Column(name = "created_by_name", nullable = false, length = 255)
    private String createdByName;

    @Column(name = "completed_by_id", length = 64)
    private String completedById;

    @Column(name = "completed_by_name", length = 255)
    private String completedByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

