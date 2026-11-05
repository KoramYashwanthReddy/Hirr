package com.hyrrapp.modules.billing.security.abuse;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_security_incidents", indexes = {
        @Index(name = "idx_sec_incidents_status_created", columnList = "status, created_at DESC"),
        @Index(name = "idx_sec_incidents_type_actor", columnList = "incident_type, actor_id"),
        @Index(name = "idx_sec_incidents_tenant", columnList = "tenant_id, created_at DESC"),
        @Index(name = "idx_sec_incidents_ip", columnList = "client_ip, created_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingSecurityIncidentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_id", nullable = false, unique = true, length = 128)
    private String incidentId;

    @Column(name = "incident_type", nullable = false, length = 64)
    private String incidentType;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String severity = "HIGH";

    @Column(name = "actor_id", length = 128)
    private String actorId;

    @Column(name = "actor_email", length = 150)
    private String actorEmail;

    @Column(name = "tenant_id", length = 100)
    private String tenantId;

    @Column(name = "client_ip", length = 45)
    private String clientIp;

    @Column(length = 255)
    private String endpoint;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(nullable = false, length = 500)
    private String summary;

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "NEW";

    @Column(name = "event_count", nullable = false)
    @Builder.Default
    private int eventCount = 1;

    @Column(name = "last_observed_at", nullable = false)
    @Builder.Default
    private LocalDateTime lastObservedAt = LocalDateTime.now();

    @Column(name = "investigated_by", length = 150)
    private String investigatedBy;

    @Column(name = "investigation_notes", columnDefinition = "TEXT")
    private String investigationNotes;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    public void onPrePersist() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.lastObservedAt == null) this.lastObservedAt = LocalDateTime.now();
    }
}

