package com.hyrrapp.modules.resumeintelligence.skills.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillCanonicalizationStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "resume_skill_canonicalizations",
        indexes = {
                @Index(name = "idx_resume_skills_version", columnList = "resume_version_id"),
                @Index(name = "idx_resume_skills_doc", columnList = "document_id"),
                @Index(name = "idx_resume_skills_candidate", columnList = "candidate_id"),
                @Index(name = "idx_resume_skills_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeSkillCanonicalizationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_version_id", nullable = false, unique = true)
    private ResumeVersion resumeVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    private UserDocument document;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    private User candidate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private SkillCanonicalizationStatus status;

    @Column(name = "status_display", length = 255)
    private String statusDisplay;

    @Column(name = "canonical_skills_count", nullable = false)
    @Builder.Default
    private int canonicalSkillsCount = 0;

    @Column(name = "ambiguous_skills_count", nullable = false)
    @Builder.Default
    private int ambiguousSkillsCount = 0;

    @Column(name = "unrecognized_skills_count", nullable = false)
    @Builder.Default
    private int unrecognizedSkillsCount = 0;

    @Column(name = "canonicalized_skills_json", columnDefinition = "TEXT")
    private String canonicalizedSkillsJson;

    @Column(name = "ambiguous_skills_json", columnDefinition = "TEXT")
    private String ambiguousSkillsJson;

    @Column(name = "unrecognized_skills_json", columnDefinition = "TEXT")
    private String unrecognizedSkillsJson;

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

