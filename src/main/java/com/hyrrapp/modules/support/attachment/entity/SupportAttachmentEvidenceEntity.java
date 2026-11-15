package com.hyrrapp.modules.support.attachment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

/**
 * Append-Only Evidence Record for Attachment Lifecycle Operations.
 *
 * Invariant: Historical records cannot be modified or deleted via ordinary application APIs.
 */
@Entity
@Table(name = "support_attachment_evidence")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAttachmentEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", nullable = false, unique = true, length = 64)
    private String evidenceId;

    @Column(name = "attachment_id", nullable = false, length = 64)
    private String attachmentId;

    @Column(name = "ticket_reference", nullable = false, length = 32)
    private String ticketReference;

    @Column(name = "content_version", nullable = false)
    @Builder.Default
    private Integer contentVersion = 1;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "event_timestamp", nullable = false)
    @Builder.Default
    private Instant eventTimestamp = Instant.now();

    @Column(name = "actor_type", nullable = false, length = 32)
    @Builder.Default
    private String actorType = "SYSTEM"; // 'USER', 'AGENT', 'ADMIN', 'SYSTEM', 'SCHEDULER'

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "actor_email", length = 255)
    private String actorEmail;

    @Column(name = "actor_name", length = 150)
    private String actorName;

    @Column(name = "actor_role", length = 100)
    private String actorRole;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "reason_code", length = 128)
    private String reasonCode;

    @Column(name = "expected_checksum", length = 64)
    private String expectedChecksum;

    @Column(name = "observed_checksum", length = 64)
    private String observedChecksum;

    @Column(name = "retention_policy_id", length = 64)
    private String retentionPolicyId;

    @Column(name = "retention_deadline")
    private Instant retentionDeadline;

    @Column(name = "outcome", nullable = false, length = 32)
    @Builder.Default
    private String outcome = "SUCCESS"; // 'SUCCESS', 'FAILURE', 'WARNING', 'BLOCKED'

    @Column(name = "details", length = 1000)
    private String details;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
