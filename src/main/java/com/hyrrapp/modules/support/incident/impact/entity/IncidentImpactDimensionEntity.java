package com.hyrrapp.modules.support.incident.impact.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "incident_impact_dimensions",
        indexes = {
                @Index(name = "idx_iid_assessment_id", columnList = "assessment_id"),
                @Index(name = "idx_iid_type", columnList = "dimension_type"),
                @Index(name = "idx_iid_impact_level", columnList = "impact_level")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentImpactDimensionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false)
    private Long assessmentId;

    @Column(name = "dimension_type", nullable = false, length = 64)
    private String dimensionType;

    @Column(name = "scope_name", nullable = false, length = 255)
    private String scopeName;

    @Column(name = "impact_level", nullable = false, length = 32)
    @Builder.Default
    private String impactLevel = "PROBABLE";

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "severity_impact", nullable = false, length = 32)
    @Builder.Default
    private String severityImpact = "MODERATE";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

