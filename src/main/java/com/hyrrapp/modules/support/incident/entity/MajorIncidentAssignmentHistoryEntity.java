package com.hyrrapp.modules.support.incident.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "major_incident_assignment_history",
        indexes = {
                @Index(name = "idx_miah_incident_id", columnList = "incident_id"),
                @Index(name = "idx_miah_assigned_at", columnList = "assigned_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentAssignmentHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "previous_commander_id", length = 64)
    private String previousCommanderId;

    @Column(name = "previous_commander_name", length = 255)
    private String previousCommanderName;

    @Column(name = "new_commander_id", nullable = false, length = 64)
    private String newCommanderId;

    @Column(name = "new_commander_name", nullable = false, length = 255)
    private String newCommanderName;

    @Column(name = "assignment_role", nullable = false, length = 64)
    @Builder.Default
    private String assignmentRole = "INCIDENT_COMMANDER";

    @Column(name = "assignment_reason", columnDefinition = "TEXT")
    private String assignmentReason;

    @Column(name = "assigned_by_id", nullable = false, length = 64)
    private String assignedById;

    @Column(name = "assigned_by_name", nullable = false, length = 255)
    private String assignedByName;

    @CreationTimestamp
    @Column(name = "assigned_at", nullable = false, updatable = false)
    private LocalDateTime assignedAt;
}

