package com.hyrrapp.modules.support.analytics.performance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_performance_analytics_audit_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportPerformanceAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email", nullable = false, length = 128)
    private String userEmail;

    @Column(name = "dimension", nullable = false, length = 32)
    private String dimension;

    @Column(name = "target_entity_id", length = 64)
    private String targetEntityId;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "filter_params", columnDefinition = "TEXT")
    private String filterParams;

    @Column(name = "execution_duration_ms", nullable = false)
    private long executionDurationMs;

    @Column(name = "client_ip", length = 64)
    private String clientIp;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}

