package com.hyrrapp.modules.resumeintelligence.layout.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutCompatibilityStatus;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutProfile;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted layout adaptation result for a resume version (Module 05).
 */
@Entity
@Table(name = "resume_layout_adaptations", uniqueConstraints = {
        @UniqueConstraint(name = "uq_resume_layout_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeLayoutAdaptationEntity {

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
    @Column(name = "layout_profile", nullable = false, length = 50)
    private LayoutProfile layoutProfile;

    @Enumerated(EnumType.STRING)
    @Column(name = "compatibility_status", nullable = false, length = 50)
    private LayoutCompatibilityStatus compatibilityStatus;

    @Lob
    @Column(name = "adapted_text", columnDefinition = "TEXT")
    private String adaptedText;

    @Lob
    @Column(name = "structural_blocks_json", columnDefinition = "TEXT")
    private String structuralBlocksJson;

    @Column(name = "stripped_headers_count", nullable = false)
    @Builder.Default
    private Integer strippedHeadersCount = 0;

    @Column(name = "stripped_footers_count", nullable = false)
    @Builder.Default
    private Integer strippedFootersCount = 0;

    @Column(name = "warnings", length = 2000)
    private String warnings;

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private Long durationMs = 0L;

    @Column(name = "adapted_at", nullable = false)
    private LocalDateTime adaptedAt;

    @PrePersist
    public void onPrePersist() {
        if (adaptedAt == null) {
            adaptedAt = LocalDateTime.now();
        }
        if (strippedHeadersCount == null) strippedHeadersCount = 0;
        if (strippedFootersCount == null) strippedFootersCount = 0;
        if (durationMs == null) durationMs = 0L;
    }
}

