package com.hyrrapp.common.iam.certification;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.certification.CertificationModels.*;

@Entity
@Table(name = "iam_certification_campaigns")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CertificationCampaignEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "campaign_code", nullable = false, unique = true, length = 64) private String campaignCode;
    @Column(nullable = false, length = 200) private String title;
    @Enumerated(EnumType.STRING) @Column(name = "campaign_type", nullable = false, length = 24) private CampaignType campaignType;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private CertScopeType scopeType;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(length = 120) private String department;
    @Column(length = 120) private String workspace;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 36) private CampaignStatus status;
    @Column(name = "scheduled_start_at", nullable = false) private Instant scheduledStartAt;
    @Column(name = "due_at", nullable = false) private Instant dueAt;
    @Column(name = "completed_at") private Instant completedAt;
    @Enumerated(EnumType.STRING) @Column(name = "overdue_policy", nullable = false, length = 24) @Builder.Default private OverduePolicy overduePolicy = OverduePolicy.ESCALATE;
    @Column(name = "created_by", nullable = false) private Long createdBy;
    @Column(name = "idempotency_key", length = 120) private String idempotencyKey;
    @Column(name = "security_revision", nullable = false) @Builder.Default private long securityRevision = 0L;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
