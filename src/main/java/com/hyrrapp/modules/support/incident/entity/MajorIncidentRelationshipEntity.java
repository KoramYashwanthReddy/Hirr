package com.hyrrapp.modules.support.incident.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "major_incident_relationships",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_mir_relationship_id", columnNames = {"relationship_id"}),
                @UniqueConstraint(name = "uk_mir_source_target_type", columnNames = {"source_incident_id", "target_incident_id", "relationship_type"})
        },
        indexes = {
                @Index(name = "idx_mir_source_id", columnList = "source_incident_id"),
                @Index(name = "idx_mir_target_id", columnList = "target_incident_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentRelationshipEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "relationship_id", nullable = false, unique = true, length = 64)
    private String relationshipId;

    @Column(name = "source_incident_id", nullable = false)
    private Long sourceIncidentId;

    @Column(name = "target_incident_id", nullable = false)
    private Long targetIncidentId;

    @Column(name = "relationship_type", nullable = false, length = 64)
    @Builder.Default
    private String relationshipType = "RELATES_TO";

    @Column(name = "rationale", columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "created_by_id", nullable = false, length = 64)
    private String createdById;

    @Column(name = "created_by_name", nullable = false, length = 255)
    private String createdByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

