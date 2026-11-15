package com.hyrrapp.common.incident.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_security_events")
public class SecurityEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "event_timestamp", nullable = false)
    @Builder.Default
    private Instant eventTimestamp = Instant.now();

    @Column(name = "source_component", nullable = false, length = 64)
    private String sourceComponent;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM";

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", length = 128)
    private String actorEmail;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "resource_type", length = 64)
    private String resourceType;

    @Column(name = "resource_id", length = 128)
    private String resourceId;

    @Column(name = "detection_fingerprint", nullable = false, length = 128)
    private String detectionFingerprint;

    @Column(name = "outcome", nullable = false, length = 32)
    @Builder.Default
    private String outcome = "DETECTED";

    @Column(name = "sanitized_metadata_json", columnDefinition = "TEXT")
    private String sanitizedMetadataJson;

    @Column(name = "processed", nullable = false)
    @Builder.Default
    private Boolean processed = false;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

