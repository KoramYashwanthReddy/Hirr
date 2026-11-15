package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_customer_interactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerInteractionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "interaction_id", nullable = false, unique = true, length = 64)
    private String interactionId;

    @Column(name = "relationship_id", nullable = false, length = 64)
    private String relationshipId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "interaction_type", nullable = false, length = 64)
    private String interactionType; // CUSTOMER_MEETING, CUSTOMER_CALL, CUSTOMER_EMAIL, SUPPORT_REVIEW, BUSINESS_REVIEW, INTERNAL_REVIEW, FOLLOW_UP, GENERAL_NOTE

    @Column(name = "subject", nullable = false)
    private String subject;

    @Column(name = "summary", nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "internal_notes", columnDefinition = "TEXT")
    private String internalNotes;

    @Column(name = "occurred_at", nullable = false)
    @Builder.Default
    private LocalDateTime occurredAt = LocalDateTime.now();

    @Column(name = "recorded_by_id", nullable = false)
    private Long recordedById;

    @Column(name = "recorded_by_name", nullable = false, length = 128)
    private String recordedByName;

    @Column(name = "visibility", nullable = false, length = 32)
    @Builder.Default
    private String visibility = "INTERNAL_ONLY"; // INTERNAL_ONLY, RESTRICTED_LEADERSHIP

    @Column(name = "related_ticket_reference", length = 64)
    private String relatedTicketReference;

    @Column(name = "related_objective_id", length = 64)
    private String relatedObjectiveId;

    @Column(name = "follow_up_required", nullable = false)
    @Builder.Default
    private Boolean followUpRequired = false;

    @Column(name = "follow_up_date")
    private LocalDateTime followUpDate;

    @Column(name = "follow_up_owner_id")
    private Long followUpOwnerId;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
