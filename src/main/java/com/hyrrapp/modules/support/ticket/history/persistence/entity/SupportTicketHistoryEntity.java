package com.hyrrapp.modules.support.ticket.history.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_ticket_history")
@Getter
@Setter
@NoArgsConstructor
public class SupportTicketHistoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "history_id", nullable = false, unique = true, length = 64)
    private String historyId;
    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;
    @Column(name = "public_reference", nullable = false, length = 32)
    private String publicReference;
    @Column(name = "activity_type", nullable = false, length = 64)
    private String activityType;
    @Column(nullable = false, length = 255)
    private String summary;
    @Column(columnDefinition = "TEXT")
    private String description;
    @Column(name = "actor_user_id")
    private Long actorUserId;
    @Column(name = "actor_email", length = 128)
    private String actorEmail;
    @Column(name = "actor_display_name", length = 128)
    private String actorDisplayName;
    @Column(name = "actor_type", nullable = false, length = 32)
    private String actorType;
    @Column(name = "previous_value", columnDefinition = "TEXT")
    private String previousValue;
    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;
    @Column(name = "field_name", length = 64)
    private String fieldName;
    @Column(columnDefinition = "TEXT")
    private String reason;
    @Column(nullable = false, length = 32)
    private String visibility;
    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;
    @Column(name = "correlation_id", length = 64)
    private String correlationId;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
