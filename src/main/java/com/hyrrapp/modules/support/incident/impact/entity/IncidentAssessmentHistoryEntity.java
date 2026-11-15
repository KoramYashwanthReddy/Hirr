package com.hyrrapp.modules.support.incident.impact.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "incident_assessment_history",
        indexes = {
                @Index(name = "idx_iah_assessment_id", columnList = "assessment_id"),
                @Index(name = "idx_iah_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentAssessmentHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false)
    private Long assessmentId;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "previous_status", length = 64)
    private String previousStatus;

    @Column(name = "new_status", length = 64)
    private String newStatus;

    @Column(name = "change_summary", nullable = false, columnDefinition = "TEXT")
    private String changeSummary;

    @Column(name = "actor_id", nullable = false, length = 64)
    private String actorId;

    @Column(name = "actor_name", nullable = false, length = 255)
    private String actorName;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

