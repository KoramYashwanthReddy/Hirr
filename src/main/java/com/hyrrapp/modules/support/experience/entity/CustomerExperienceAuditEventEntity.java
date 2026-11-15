package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cx_audit_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerExperienceAuditEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "entity_type", nullable = false, length = 64)
    private String entityType; // SURVEY, INVITATION, RESPONSE, REPEAT_CONTACT

    @Column(name = "entity_id", nullable = false, length = 64)
    private String entityId;

    @Column(name = "action", nullable = false, length = 64)
    private String action; // SURVEY_CREATED, SURVEY_PUBLISHED, INVITATION_SENT, FEEDBACK_SUBMITTED, REPEAT_CONTACT_DETECTED, CLASSIFICATION_CORRECTED

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_name", length = 128)
    private String actorName;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

