package com.hyrrapp.modules.resumeintelligence.qualifications.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.qualifications.enums.QualificationsExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted qualifications extraction result (Education, Certifications, Projects, Languages)
 * for a specific resume version.
 */
@Entity
@Table(name = "resume_qualification_extractions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_resume_qualifications_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeQualificationExtractionEntity {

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

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private QualificationsExtractionStatus status;

    @Column(name = "status_display", length = 255)
    private String statusDisplay;

    @Column(name = "education_count", nullable = false)
    @Builder.Default
    private int educationCount = 0;

    @Column(name = "certifications_count", nullable = false)
    @Builder.Default
    private int certificationsCount = 0;

    @Column(name = "projects_count", nullable = false)
    @Builder.Default
    private int projectsCount = 0;

    @Column(name = "languages_count", nullable = false)
    @Builder.Default
    private int languagesCount = 0;

    @Lob
    @Column(name = "education_json", columnDefinition = "TEXT")
    private String educationJson;

    @Lob
    @Column(name = "certifications_json", columnDefinition = "TEXT")
    private String certificationsJson;

    @Lob
    @Column(name = "projects_json", columnDefinition = "TEXT")
    private String projectsJson;

    @Lob
    @Column(name = "languages_json", columnDefinition = "TEXT")
    private String languagesJson;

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

