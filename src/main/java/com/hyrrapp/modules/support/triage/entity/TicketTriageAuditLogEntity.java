package com.hyrrapp.modules.support.triage.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ticket_triage_audit_logs",
        indexes = {
                @Index(name = "idx_sttal_ticket_ref", columnList = "ticket_reference"),
                @Index(name = "idx_sttal_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketTriageAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType; // CLASSIFICATION_REQUESTED, DUPLICATE_CHECK_RUN, ROUTING_ACCEPTED

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "actor_user_id", nullable = false, length = 64)
    private String actorUserId;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

