package com.hyrrapp.modules.support.incident.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "major_incident_timeline_events",
        indexes = {
                @Index(name = "idx_mite_incident_id", columnList = "incident_id"),
                @Index(name = "idx_mite_occurred_at", columnList = "occurred_at ASC"),
                @Index(name = "idx_mite_event_type", columnList = "event_type")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentTimelineEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "event_summary", nullable = false, length = 500)
    private String eventSummary;

    @Column(name = "structured_payload", columnDefinition = "TEXT")
    private String structuredPayload;

    @Column(name = "actor_id", nullable = false, length = 64)
    private String actorId;

    @Column(name = "actor_name", nullable = false, length = 255)
    private String actorName;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @CreationTimestamp
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;
}

