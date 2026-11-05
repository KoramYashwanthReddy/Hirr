package com.hyrrapp.modules.superadmin.operations.entity;

import com.hyrrapp.modules.superadmin.operations.enums.IncidentCategory;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentLifecycleStatus;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentSeverity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "admin_incidents", indexes = {
        @Index(name = "idx_admin_incidents_status_sev", columnList = "status, severity"),
        @Index(name = "idx_admin_incidents_created_at", columnList = "created_at"),
        @Index(name = "idx_admin_incidents_tenant_id", columnList = "tenant_id"),
        @Index(name = "idx_admin_incidents_linked_alert", columnList = "linked_alert_id"),
        @Index(name = "idx_admin_incidents_correlation_id", columnList = "correlation_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminIncidentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_id", nullable = false, unique = true, length = 64)
    private String incidentId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private IncidentCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    private IncidentSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private IncidentLifecycleStatus status;

    @Column(name = "affected_service", length = 100)
    private String affectedService;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "assigned_to", length = 100)
    private String assignedTo;

    @Column(name = "reported_by", nullable = false, length = 100)
    private String reportedBy;

    @Column(name = "linked_alert_id", length = 64)
    private String linkedAlertId;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "root_cause", columnDefinition = "TEXT")
    private String rootCause;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = IncidentLifecycleStatus.OPEN;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

