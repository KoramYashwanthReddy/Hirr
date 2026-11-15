package com.hyrrapp.modules.support.technical.problem.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_problem_workarounds",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_spw_reference", columnNames = {"workaround_reference"})
        },
        indexes = {
                @Index(name = "idx_spw_problem_id", columnList = "problem_id"),
                @Index(name = "idx_spw_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportProblemWorkaroundEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "workaround_id")
    private Long workaroundId;

    @Column(name = "workaround_reference", nullable = false, unique = true, length = 64)
    private String workaroundReference;

    @Column(name = "problem_id", nullable = false)
    private Long problemId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "applicability_conditions", columnDefinition = "TEXT")
    private String applicabilityConditions;

    @Column(name = "implementation_instructions", nullable = false, columnDefinition = "TEXT")
    private String implementationInstructions;

    @Column(name = "known_limitations", columnDefinition = "TEXT")
    private String knownLimitations;

    @Column(name = "safety_considerations", columnDefinition = "TEXT")
    private String safetyConsiderations;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "DRAFT";

    @Column(name = "created_by_id", length = 128)
    private String createdById;

    @Column(name = "created_by_name", length = 128)
    private String createdByName;

    @Column(name = "reviewed_by_id", length = 128)
    private String reviewedById;

    @Column(name = "reviewed_by_name", length = 128)
    private String reviewedByName;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
