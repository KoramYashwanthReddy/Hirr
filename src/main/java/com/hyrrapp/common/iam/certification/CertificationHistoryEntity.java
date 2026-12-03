package com.hyrrapp.common.iam.certification;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "iam_certification_history")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CertificationHistoryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "campaign_id", nullable = false) private Long campaignId;
    @Column(name = "item_id") private Long itemId;
    @Column(name = "principal_id") private Long principalId;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "event_type", nullable = false, length = 48) private String eventType;
    @Column(name = "previous_status", length = 36) private String previousStatus;
    @Column(name = "new_status", nullable = false, length = 36) private String newStatus;
    @Column(name = "actor_id") private Long actorId;
    @Column(name = "actor_username", nullable = false, length = 160) private String actorUsername;
    @Column(nullable = false, length = 500) private String details;
    @Column(name = "security_revision", nullable = false) private long securityRevision;
    @Column(name = "correlation_id", length = 120) private String correlationId;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
}
