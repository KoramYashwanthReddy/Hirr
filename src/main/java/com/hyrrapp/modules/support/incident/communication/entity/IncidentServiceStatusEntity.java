package com.hyrrapp.modules.support.incident.communication.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "incident_service_statuses", indexes = {
        @Index(name = "idx_iss_service_name", columnList = "service_name"),
        @Index(name = "idx_iss_status", columnList = "current_status"),
        @Index(name = "idx_iss_incident_id", columnList = "incident_id"),
        @Index(name = "idx_iss_visibility", columnList = "visibility")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentServiceStatusEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_id")
    private Long incidentId;

    @Column(name = "incident_reference", length = 64)
    private String incidentReference;

    @Column(name = "service_name", nullable = false, length = 64)
    private String serviceName;

    @Column(name = "service_display_name", nullable = false, length = 255)
    private String serviceDisplayName;

    @Column(name = "current_status", nullable = false, length = 64)
    @Builder.Default
    private String currentStatus = "OPERATIONAL";

    @Column(name = "status_summary", columnDefinition = "TEXT")
    private String statusSummary;

    @Column(name = "visibility", nullable = false, length = 64)
    @Builder.Default
    private String visibility = "PUBLIC_STATUS";

    @Column(name = "last_reported_at", nullable = false)
    private LocalDateTime lastReportedAt;

    @Column(name = "reported_by_user_id", length = 64)
    private String reportedByUserId;

    @Column(name = "reported_by_name", length = 255)
    private String reportedByName;

    @Column(name = "communication_id")
    private Long communicationId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

