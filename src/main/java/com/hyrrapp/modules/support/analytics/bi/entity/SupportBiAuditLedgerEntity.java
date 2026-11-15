package com.hyrrapp.modules.support.analytics.bi.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_support_bi_audit_ledger")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBiAuditLedgerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "dashboard_role", nullable = false, length = 64)
    private String dashboardRole;

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "actor_email", length = 256)
    private String actorEmail;

    @Column(name = "filter_summary", length = 512)
    private String filterSummary;

    @Column(name = "outcome", nullable = false, length = 32)
    private String outcome;

    @Column(name = "details", length = 1024)
    private String details;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}

