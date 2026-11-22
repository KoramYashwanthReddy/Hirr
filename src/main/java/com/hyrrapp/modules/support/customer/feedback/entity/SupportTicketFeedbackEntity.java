package com.hyrrapp.modules.support.customer.feedback.entity;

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
@Table(name = "support_ticket_feedback")
@Getter
@Setter
@NoArgsConstructor
public class SupportTicketFeedbackEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feedback_id", nullable = false, unique = true, length = 64)
    private String feedbackId;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(name = "public_reference", nullable = false, length = 32)
    private String publicReference;

    @Column(name = "requester_user_id", nullable = false)
    private Long requesterUserId;

    @Column(name = "requester_email", nullable = false, length = 128)
    private String requesterEmail;

    @Column(name = "requester_name", length = 128)
    private String requesterName;

    @Column(nullable = false)
    private int rating;

    @Column(name = "feedback_category", length = 64)
    private String feedbackCategory;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @jakarta.persistence.PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
