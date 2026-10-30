package com.hyrrapp.modules.candidate.interviewprep.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "interview_prep_resources",
        indexes = {
                @Index(name = "idx_ipr_category_published", columnList = "category, is_published"),
                @Index(name = "idx_ipr_featured", columnList = "is_featured")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewPrepResource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    @Builder.Default
    private PrepResourceCategory category = PrepResourceCategory.GENERAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, length = 64)
    @Builder.Default
    private PrepResourceType resourceType = PrepResourceType.ARTICLE;

    @Column(name = "content_or_url", nullable = false, columnDefinition = "TEXT")
    private String contentOrUrl;

    @Column(name = "estimated_read_time_minutes")
    @Builder.Default
    private Integer estimatedReadTimeMinutes = 10;

    @Column(name = "is_published", nullable = false)
    @Builder.Default
    private boolean isPublished = true;

    @Column(name = "is_featured", nullable = false)
    @Builder.Default
    private boolean isFeatured = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

