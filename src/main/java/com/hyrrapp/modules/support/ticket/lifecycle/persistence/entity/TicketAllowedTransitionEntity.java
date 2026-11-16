package com.hyrrapp.modules.support.ticket.lifecycle.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_ticket_allowed_transitions")
@Getter
@Setter
@NoArgsConstructor
public class TicketAllowedTransitionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transition_key", nullable = false, unique = true, length = 64)
    private String transitionKey;

    @Column(name = "from_status", nullable = false, length = 32)
    private String fromStatus;

    @Column(name = "to_status", nullable = false, length = 32)
    private String toStatus;

    @Column(name = "allowed_roles", nullable = false, length = 128)
    private String allowedRoles;

    @Column(name = "requires_reason", nullable = false)
    private boolean requiresReason;

    @Column(name = "requires_resolution_summary", nullable = false)
    private boolean requiresResolutionSummary;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;
}
