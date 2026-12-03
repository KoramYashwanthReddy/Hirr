package com.hyrrapp.common.iam.pam;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "iam_privileged_activity_history")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedActivityHistoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id")
    private Long sessionId;

    @Column(name = "eligibility_id")
    private Long eligibilityId;

    @Column(name = "principal_id", nullable = false)
    private Long principalId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "event_type", nullable = false, length = 48)
    private String eventType;

    @Column(name = "previous_status", length = 32)
    private String previousStatus;

    @Column(name = "new_status", nullable = false, length = 32)
    private String newStatus;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_username", nullable = false, length = 160)
    private String actorUsername;

    @Column(nullable = false, length = 500)
    private String details;

    @Column(name = "security_revision", nullable = false)
    private long securityRevision;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
