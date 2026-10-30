package com.hyrrapp.modules.recruitment.calibration.entity;

import com.hyrrapp.modules.recruitment.calibration.enums.CommentAgreement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "calibration_discussion_comments",
        indexes = {
                @Index(name = "idx_calibration_comments_topic", columnList = "topic_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalibrationDiscussionComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id", nullable = false)
    @ToString.Exclude
    private CalibrationDiscussionTopic topic;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "author_user_id", nullable = false)
    private Long authorUserId;

    @Column(name = "comment_text", nullable = false, columnDefinition = "TEXT")
    private String commentText;

    @Enumerated(EnumType.STRING)
    @Column(name = "agreement_flag", length = 30)
    @Builder.Default
    private CommentAgreement agreementFlag = CommentAgreement.NONE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.agreementFlag == null) this.agreementFlag = CommentAgreement.NONE;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
