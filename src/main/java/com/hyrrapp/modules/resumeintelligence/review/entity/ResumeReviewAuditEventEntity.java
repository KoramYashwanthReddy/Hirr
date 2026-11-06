package com.hyrrapp.modules.resumeintelligence.review.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewAuditAction;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "resume_review_audit_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeReviewAuditEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staging_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeExtractionStagingEntity staging;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_version_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeVersion resumeVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User actor;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 50)
    private ReviewAuditAction actionType;

    @Column(name = "revision_number", nullable = false)
    private int revisionNumber;

    @Column(name = "field_identifier", length = 100)
    private String fieldIdentifier;

    @Column(name = "previous_value", columnDefinition = "TEXT")
    private String previousValue;

    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}

