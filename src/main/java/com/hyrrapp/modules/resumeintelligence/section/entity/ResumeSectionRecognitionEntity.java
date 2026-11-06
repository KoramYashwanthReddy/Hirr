package com.hyrrapp.modules.resumeintelligence.section.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.section.enums.RecognitionStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted section recognition result for a resume version (Module 06).
 */
@Entity
@Table(name = "resume_section_recognitions", uniqueConstraints = {
        @UniqueConstraint(name = "uq_resume_section_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeSectionRecognitionEntity {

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

    @Column(name = "engine_version", nullable = false, length = 50)
    @Builder.Default
    private String engineVersion = "1.0.0";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private RecognitionStatus status;

    @Column(name = "sections_count", nullable = false)
    @Builder.Default
    private Integer sectionsCount = 0;

    @Column(name = "sections_detected", length = 500)
    private String sectionsDetected;

    @Lob
    @Column(name = "sections_json", columnDefinition = "TEXT")
    private String sectionsJson;

    @Lob
    @Column(name = "unclassified_content", columnDefinition = "TEXT")
    private String unclassifiedContent;

    @Column(name = "warnings", length = 2000)
    private String warnings;

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private Long durationMs = 0L;

    @Column(name = "recognized_at", nullable = false)
    private LocalDateTime recognizedAt;

    @PrePersist
    public void onPrePersist() {
        if (recognizedAt == null) recognizedAt = LocalDateTime.now();
        if (engineVersion == null) engineVersion = "1.0.0";
        if (sectionsCount == null) sectionsCount = 0;
        if (durationMs == null) durationMs = 0L;
    }
}

