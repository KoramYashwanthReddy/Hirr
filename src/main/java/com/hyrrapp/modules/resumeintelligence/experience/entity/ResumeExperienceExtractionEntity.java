package com.hyrrapp.modules.resumeintelligence.experience.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.experience.enums.ExperienceExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted employment and career history extraction result for a specific resume version.
 */
@Entity
@Table(name = "resume_experience_extractions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_resume_experience_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeExperienceExtractionEntity {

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
    private ExperienceExtractionStatus status;

    @Column(name = "records_count", nullable = false)
    @Builder.Default
    private int recordsCount = 0;

    @Column(name = "complete_records_count", nullable = false)
    @Builder.Default
    private int completeRecordsCount = 0;

    @Column(name = "missing_fields_count", nullable = false)
    @Builder.Default
    private int missingFieldsCount = 0;

    @Column(name = "ambiguous_dates_count", nullable = false)
    @Builder.Default
    private int ambiguousDatesCount = 0;

    @Lob
    @Column(name = "records_json", columnDefinition = "TEXT")
    private String recordsJson;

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

