package com.hyrrapp.modules.support.triage.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ticket_classification_history",
        indexes = {
                @Index(name = "idx_stch_classification_id", columnList = "classification_id"),
                @Index(name = "idx_stch_ticket_ref", columnList = "ticket_reference")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketClassificationHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "classification_id", nullable = false)
    private Long classificationId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "action", nullable = false, length = 64)
    private String action; // GENERATED, ACCEPTED, CORRECTED, REJECTED

    @Column(name = "previous_category_name", length = 128)
    private String previousCategoryName;

    @Column(name = "new_category_name", length = 128)
    private String newCategoryName;

    @Column(name = "actor_user_id", nullable = false, length = 64)
    private String actorUserId;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

