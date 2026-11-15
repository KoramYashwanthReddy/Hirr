package com.hyrrapp.modules.support.incident.review.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "review_evidence_references",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_rer_ref", columnNames = {"evidence_reference"})
        },
        indexes = {
                @Index(name = "idx_rer_ref", columnList = "evidence_reference"),
                @Index(name = "idx_rer_review_id", columnList = "review_id"),
                @Index(name = "idx_rer_finding_id", columnList = "finding_id"),
                @Index(name = "idx_rer_type", columnList = "evidence_type")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewEvidenceReferenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_reference", nullable = false, unique = true, length = 64)
    private String evidenceReference;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    @Column(name = "review_reference", length = 64)
    private String reviewReference;

    @Column(name = "finding_id")
    private Long findingId;

    @Column(name = "evidence_type", nullable = false, length = 64)
    @Builder.Default
    private String evidenceType = "LOG_EXTRACT";

    @Column(name = "evidence_title", length = 255)
    private String evidenceTitle;

    @Column(name = "source_system", length = 128)
    private String sourceSystem;

    @Column(name = "source_identifier", length = 255)
    private String sourceIdentifier;

    @Column(name = "uri_or_location", length = 512)
    private String uriOrLocation;

    @Column(name = "file_hash_sha256", length = 128)
    private String fileHashSha256;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "confidentiality_level", nullable = false, length = 64)
    @Builder.Default
    private String confidentialityLevel = "INTERNAL";

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "verified_by_user_id", length = 64)
    private String verifiedByUserId;

    @Column(name = "verified_by_name", length = 255)
    private String verifiedByName;

    @Column(name = "is_verified", nullable = false)
    @Builder.Default
    private Boolean isVerified = false;

    @Column(name = "author_user_id", length = 64)
    private String authorUserId;

    @Column(name = "author_name", length = 255)
    private String authorName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Aliases
    public String getUploadedByUserId() {
        return authorUserId;
    }

    public void setUploadedByUserId(String id) {
        this.authorUserId = id;
    }
}
