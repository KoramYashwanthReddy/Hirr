package com.hyrrapp.modules.support.incident.review.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "review_timeline_annotations",
        indexes = {
                @Index(name = "idx_rta_review_id", columnList = "review_id"),
                @Index(name = "idx_rta_timestamp", columnList = "event_timestamp ASC"),
                @Index(name = "idx_rta_source_type", columnList = "source_type")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewTimelineAnnotationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    @Column(name = "review_reference", length = 64)
    private String reviewReference;

    @Column(name = "event_timestamp", nullable = false)
    private LocalDateTime eventTimestamp;

    @Column(name = "source_type", nullable = false, length = 64)
    @Builder.Default
    private String sourceType = "MANUAL_ANNOTATION";

    @Column(name = "source_reference", length = 128)
    private String sourceReference;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "annotation_type", length = 64)
    @Builder.Default
    private String annotationType = "OBSERVATION";

    @Column(name = "is_reviewer_observation", nullable = false)
    @Builder.Default
    private Boolean isReviewerObservation = true;

    @Column(name = "is_milestone")
    @Builder.Default
    private Boolean isMilestone = false;

    @Column(name = "author_user_id", length = 64)
    private String authorUserId;

    @Column(name = "author_name", length = 255)
    private String authorName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Aliases
    public LocalDateTime getTimestamp() {
        return eventTimestamp;
    }

    public void setTimestamp(LocalDateTime ts) {
        this.eventTimestamp = ts;
    }

    public String getEventSource() {
        return sourceType;
    }

    public void setEventSource(String source) {
        this.sourceType = source;
    }

    public String getSourceReferenceId() {
        return sourceReference;
    }

    public void setSourceReferenceId(String refId) {
        this.sourceReference = refId;
    }

    public String getCreatedByUserId() {
        return authorUserId;
    }

    public void setCreatedByUserId(String id) {
        this.authorUserId = id;
    }
}
