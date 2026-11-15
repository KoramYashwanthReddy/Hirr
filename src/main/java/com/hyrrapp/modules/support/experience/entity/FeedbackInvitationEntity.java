package com.hyrrapp.modules.support.experience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cx_feedback_invitations", uniqueConstraints = {
    @UniqueConstraint(name = "uq_cxfi_ticket_survey_ver", columnNames = {"ticket_reference", "survey_id", "survey_version"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeedbackInvitationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invitation_id", nullable = false, unique = true, length = 64)
    private String invitationId;

    @Column(name = "invitation_reference", nullable = false, unique = true, length = 64)
    private String invitationReference;

    @Column(name = "ticket_reference", nullable = false, length = 32)
    private String ticketReference;

    @Column(name = "ticket_id")
    private Long ticketId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "customer_email", nullable = false, length = 128)
    private String customerEmail;

    @Column(name = "customer_name", length = 128)
    private String customerName;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "company_name", length = 255)
    private String companyName;

    @Column(name = "survey_id", nullable = false, length = 64)
    private String surveyId;

    @Column(name = "survey_version", nullable = false)
    @Builder.Default
    private Integer surveyVersion = 1;

    @Column(name = "invitation_token_hash", length = 128)
    private String invitationTokenHash;

    @Column(name = "channel", nullable = false, length = 32)
    @Builder.Default
    private String channel = "PORTAL"; // PORTAL, EMAIL, IN_APP, SMS

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING"; // PENDING, SCHEDULED, SENT, OPENED, RESPONDED, EXPIRED, CANCELLED, FAILED

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "opened_at")
    private LocalDateTime openedAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}

