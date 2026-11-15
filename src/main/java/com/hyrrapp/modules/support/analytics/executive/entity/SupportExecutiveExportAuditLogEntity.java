package com.hyrrapp.modules.support.analytics.executive.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_executive_export_audit_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportExecutiveExportAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "export_id", length = 64)
    private String exportId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email", nullable = false, length = 128)
    private String userEmail;

    @Column(name = "company_scope", nullable = false, length = 64)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "action", nullable = false, length = 32)
    private String action; // REPORT_VIEWED, EXPORT_REQUESTED, EXPORT_DOWNLOADED, EXPORT_EXPIRED

    @Column(name = "report_type", length = 64)
    private String reportType;

    @Column(name = "client_ip", length = 64)
    private String clientIp;

    @Column(name = "execution_duration_ms", nullable = false)
    @Builder.Default
    private Long executionDurationMs = 0L;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

