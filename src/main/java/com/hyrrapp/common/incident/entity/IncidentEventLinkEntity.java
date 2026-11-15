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
@Table(name = "app_incident_event_links")
public class IncidentEventLinkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "correlation_score", nullable = false)
    @Builder.Default
    private Double correlationScore = 1.0;

    @Column(name = "linked_at", nullable = false)
    @Builder.Default
    private Instant linkedAt = Instant.now();
}

