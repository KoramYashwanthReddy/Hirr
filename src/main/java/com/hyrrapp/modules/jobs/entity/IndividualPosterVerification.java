package com.hyrrapp.modules.jobs.entity;

import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entity representing the verification and posting eligibility record for an Individual Job Poster.
 */
@Entity
@Table(
        name = "individual_poster_verifications",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_individual_poster_verifications_user", columnNames = {"user_id"})
        },
        indexes = {
                @Index(name = "idx_individual_poster_verifications_status", columnList = "status"),
                @Index(name = "idx_individual_poster_verifications_user_id", columnList = "user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IndividualPosterVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private PosterVerificationStatus status = PosterVerificationStatus.NOT_REQUESTED;

    @Column(name = "professional_title", length = 150)
    private String professionalTitle;

    @Column(name = "organization_or_business_name", length = 150)
    private String organizationOrBusinessName;

    @Column(name = "website_url", length = 255)
    private String websiteUrl;

    @Column(name = "linkedin_url", length = 255)
    private String linkedinUrl;

    @Column(name = "verification_method", length = 50)
    private String verificationMethod;

    @Column(name = "work_email", length = 150)
    private String workEmail;

    @Column(name = "work_email_verified", nullable = false)
    @Builder.Default
    private boolean workEmailVerified = false;

    @Column(name = "identity_proof_reference", length = 255)
    private String identityProofReference;

    @Column(name = "submission_notes", length = 2000)
    private String submissionNotes;

    @Column(name = "rejection_reason", length = 2000)
    private String rejectionReason;

    @Column(name = "admin_notes", length = 2000)
    private String adminNotes;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return expiresAt != null && expiresAt.isBefore(LocalDateTime.now());
    }

    public boolean isEligibleToPublish() {
        if (isExpired()) {
            return false;
        }
        return status == PosterVerificationStatus.VERIFIED;
    }

    public boolean isEligibleToDraft() {
        return status != PosterVerificationStatus.SUSPENDED && status != PosterVerificationStatus.REVOKED;
    }
}
