package com.hyrrapp.modules.resumeintelligence.contact.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted contact and personal identity extraction result for a specific resume version.
 */
@Entity
@Table(name = "resume_contact_extractions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_resume_contact_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeContactExtractionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_version_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeVersion resumeVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserDocument document;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User candidate;

    @Column(name = "full_name", length = 150)
    private String fullName;

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @Column(name = "primary_email", length = 255)
    private String primaryEmail;

    @Column(name = "additional_emails", columnDefinition = "TEXT")
    private String additionalEmails;

    @Column(name = "primary_phone", length = 50)
    private String primaryPhone;

    @Column(name = "phone_country_code", length = 10)
    private String phoneCountryCode;

    @Column(name = "additional_phones", columnDefinition = "TEXT")
    private String additionalPhones;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "state_or_region", length = 100)
    private String stateOrRegion;

    @Column(name = "country", length = 100)
    private String country;

    @Column(name = "postal_code", length = 30)
    private String postalCode;

    @Column(name = "formatted_location", length = 255)
    private String formattedLocation;

    @Column(name = "linkedin_url", length = 255)
    private String linkedinUrl;

    @Column(name = "github_url", length = 255)
    private String githubUrl;

    @Column(name = "portfolio_url", length = 255)
    private String portfolioUrl;

    @Column(name = "website_url", length = 255)
    private String websiteUrl;

    @Column(name = "additional_links", columnDefinition = "TEXT")
    private String additionalLinks;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private ContactExtractionStatus status;

    @Column(name = "fields_extracted_count", nullable = false)
    @Builder.Default
    private int fieldsExtractedCount = 0;

    @Column(name = "missing_fields", columnDefinition = "TEXT")
    private String missingFields;

    @Column(name = "ambiguous_fields", columnDefinition = "TEXT")
    private String ambiguousFields;

    @Column(name = "evidence_json", columnDefinition = "TEXT")
    private String evidenceJson;

    @Column(name = "warnings", columnDefinition = "TEXT")
    private String warnings;

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private long durationMs = 0;

    @Column(name = "extracted_at", nullable = false)
    private LocalDateTime extractedAt;

    @PrePersist
    protected void onCreate() {
        if (this.extractedAt == null) {
            this.extractedAt = LocalDateTime.now();
        }
    }
}

