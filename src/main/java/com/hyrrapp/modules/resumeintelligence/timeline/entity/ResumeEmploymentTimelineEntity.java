package com.hyrrapp.modules.resumeintelligence.timeline.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.timeline.enums.TimelineOverallStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted employment timeline, duration, and experience intelligence calculation for a resume version.
 */
@Entity
@Table(name = "resume_employment_timelines", uniqueConstraints = {
        @UniqueConstraint(name = "uk_resume_timeline_version", columnNames = {"resume_version_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeEmploymentTimelineEntity {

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
    private TimelineOverallStatus status;

    @Column(name = "gross_duration_months", nullable = false)
    @Builder.Default
    private int grossDurationMonths = 0;

    @Column(name = "distinct_duration_months", nullable = false)
    @Builder.Default
    private int distinctDurationMonths = 0;

    @Column(name = "roles_count", nullable = false)
    @Builder.Default
    private int rolesCount = 0;

    @Column(name = "overlaps_count", nullable = false)
    @Builder.Default
    private int overlapsCount = 0;

    @Column(name = "gaps_count", nullable = false)
    @Builder.Default
    private int gapsCount = 0;

    @Column(name = "excluded_roles_count", nullable = false)
    @Builder.Default
    private int excludedRolesCount = 0;

    @Lob
    @Column(name = "roles_timeline_json", columnDefinition = "TEXT")
    private String rolesTimelineJson;

    @Lob
    @Column(name = "overlaps_json", columnDefinition = "TEXT")
    private String overlapsJson;

    @Lob
    @Column(name = "gaps_json", columnDefinition = "TEXT")
    private String gapsJson;

    @Column(name = "warnings", columnDefinition = "TEXT")
    private String warnings;

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private long durationMs = 0;

    @Column(name = "calculated_at", nullable = false)
    private LocalDateTime calculatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.calculatedAt == null) {
            this.calculatedAt = LocalDateTime.now();
        }
    }
}

