package com.hyrrapp.modules.support.technical.verification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_resolution_reviews",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_srr_ref", columnNames = {"review_reference"})
        },
        indexes = {
                @Index(name = "idx_srr_ref", columnList = "review_reference"),
                @Index(name = "idx_srr_resolution_id", columnList = "resolution_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportResolutionReviewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "review_reference", nullable = false, unique = true, length = 64)
    private String reviewReference;

    @Column(name = "resolution_id", nullable = false)
    private Long resolutionId;

    @Column(name = "decision", nullable = false, length = 64)
    private String decision;

    @Column(name = "reviewer_id", nullable = false, length = 64)
    private String reviewerId;

    @Column(name = "reviewer_name", nullable = false, length = 128)
    private String reviewerName;

    @Column(name = "rationale", nullable = false, columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "conditions_or_limitations", columnDefinition = "TEXT")
    private String conditionsOrLimitations;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

