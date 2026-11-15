package com.hyrrapp.modules.support.incident.impact.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "incident_impact_assessments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_iia_reference", columnNames = {"assessment_reference"}),
                @UniqueConstraint(name = "uk_iia_incident_id", columnNames = {"incident_id"})
        },
        indexes = {
                @Index(name = "idx_iia_ref", columnList = "assessment_reference"),
                @Index(name = "idx_iia_incident", columnList = "incident_id"),
                @Index(name = "idx_iia_status", columnList = "status"),
                @Index(name = "idx_iia_confidence", columnList = "confidence_level")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentImpactAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_reference", nullable = false, unique = true, length = 64)
    private String assessmentReference;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "PRELIMINARY";

    @Column(name = "confidence_level", nullable = false, length = 32)
    @Builder.Default
    private String confidenceLevel = "MEDIUM";

    @Column(name = "confirmed_user_count")
    @Builder.Default
    private Long confirmedUserCount = 0L;

    @Column(name = "estimated_user_count")
    @Builder.Default
    private Long estimatedUserCount = 0L;

    @Column(name = "count_estimation_method", length = 128)
    private String countEstimationMethod;

    @Column(name = "is_user_count_unknown", nullable = false)
    @Builder.Default
    private Boolean isUserCountUnknown = false;

    @Column(name = "assessment_summary", nullable = false, columnDefinition = "TEXT")
    private String assessmentSummary;

    @Column(name = "limitations_notes", columnDefinition = "TEXT")
    private String limitationsNotes;

    @Column(name = "reassessment_reason", columnDefinition = "TEXT")
    private String reassessmentReason;

    @Column(name = "assessor_id", nullable = false, length = 64)
    private String assessorId;

    @Column(name = "assessor_name", nullable = false, length = 255)
    private String assessorName;

    @Column(name = "assessor_email", length = 255)
    private String assessorEmail;

    @Column(name = "assessor_role", length = 64)
    private String assessorRole;

    @Column(name = "verified_by_id", length = 64)
    private String verifiedById;

    @Column(name = "verified_by_name", length = 255)
    private String verifiedByName;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

