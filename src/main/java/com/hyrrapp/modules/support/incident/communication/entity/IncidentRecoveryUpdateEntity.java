package com.hyrrapp.modules.support.incident.communication.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "incident_recovery_updates", indexes = {
        @Index(name = "idx_iru_ref", columnList = "recovery_update_reference", unique = true),
        @Index(name = "idx_iru_incident_id", columnList = "incident_id"),
        @Index(name = "idx_iru_stage", columnList = "recovery_stage"),
        @Index(name = "idx_iru_status", columnList = "status"),
        @Index(name = "idx_iru_visibility", columnList = "visibility")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentRecoveryUpdateEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recovery_update_reference", nullable = false, unique = true, length = 64)
    private String recoveryUpdateReference;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "recovery_stage", nullable = false, length = 64)
    @Builder.Default
    private String recoveryStage = "INVESTIGATION";

    @Column(name = "summary", nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "mitigations_confirmed", columnDefinition = "TEXT")
    private String mitigationsConfirmed;

    @Column(name = "remaining_known_issues", columnDefinition = "TEXT")
    private String remainingKnownIssues;

    @Column(name = "verification_status", nullable = false, length = 64)
    @Builder.Default
    private String verificationStatus = "NOT_STARTED";

    @Column(name = "verification_details", columnDefinition = "TEXT")
    private String verificationDetails;

    @Column(name = "estimated_resolution_time")
    private LocalDateTime estimatedResolutionTime;

    @Column(name = "is_estimate_explicitly_unknown", nullable = false)
    @Builder.Default
    private Boolean isEstimateExplicitlyUnknown = true;

    @Column(name = "uncertainty_notes", columnDefinition = "TEXT")
    private String uncertaintyNotes;

    @Column(name = "visibility", nullable = false, length = 64)
    @Builder.Default
    private String visibility = "INTERNAL_ONLY";

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "DRAFT";

    @Column(name = "author_user_id", nullable = false, length = 64)
    private String authorUserId;

    @Column(name = "author_name", nullable = false, length = 255)
    private String authorName;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "published_by_user_id", length = 64)
    private String publishedByUserId;

    @Column(name = "published_by_name", length = 255)
    private String publishedByName;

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

