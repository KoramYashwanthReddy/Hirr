package com.hyrrapp.modules.support.incident.escalation.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "escalation_timeline_events",
        indexes = {
                @Index(name = "idx_ete_escalation_id", columnList = "escalation_id"),
                @Index(name = "idx_ete_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationTimelineEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "escalation_id", nullable = false)
    private Long escalationId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "previous_state", length = 64)
    private String previousState;

    @Column(name = "new_state", length = 64)
    private String newState;

    @Column(name = "summary", nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "actor_id", nullable = false, length = 64)
    private String actorId;

    @Column(name = "actor_name", nullable = false)
    private String actorName;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

