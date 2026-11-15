package com.hyrrapp.modules.support.technical.problem.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_problem_detection_candidates",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_spdc_reference", columnNames = {"detection_reference"}),
                @UniqueConstraint(name = "uk_spdc_key", columnNames = {"detection_key"})
        },
        indexes = {
                @Index(name = "idx_spdc_signature", columnList = "detection_signature"),
                @Index(name = "idx_spdc_status", columnList = "status"),
                @Index(name = "idx_spdc_key", columnList = "detection_key")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportProblemDetectionCandidateEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "candidate_id")
    private Long candidateId;

    @Column(name = "detection_reference", nullable = false, unique = true, length = 64)
    private String detectionReference;

    @Column(name = "detection_signature", nullable = false, length = 255)
    private String detectionSignature;

    @Column(name = "detection_key", nullable = false, unique = true, length = 255)
    private String detectionKey;

    @Column(name = "error_category", nullable = false, length = 64)
    private String errorCategory;

    @Column(name = "service_component", nullable = false, length = 128)
    private String serviceComponent;

    @Column(name = "endpoint_template", length = 255)
    private String endpointTemplate;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "occurrence_count", nullable = false)
    @Builder.Default
    private Integer occurrenceCount = 1;

    @Column(name = "observation_window_hours", nullable = false)
    @Builder.Default
    private Integer observationWindowHours = 24;

    @Column(name = "first_observed_at", nullable = false)
    private LocalDateTime firstObservedAt;

    @Column(name = "last_observed_at", nullable = false)
    private LocalDateTime lastObservedAt;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "NEW_CANDIDATE";

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "linked_problem_id")
    private Long linkedProblemId;

    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
