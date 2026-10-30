package com.hyrrapp.modules.recruitment.calibration.entity;

import com.hyrrapp.modules.recruitment.calibration.enums.DiscussionTopicStatus;
import com.hyrrapp.modules.recruitment.calibration.enums.DiscussionTopicType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "calibration_discussion_topics",
        indexes = {
                @Index(name = "idx_calibration_topics_workspace", columnList = "workspace_id, status"),
                @Index(name = "idx_calibration_topics_company", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalibrationDiscussionTopic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false)
    @ToString.Exclude
    private HiringCalibrationWorkspace workspace;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "criterion_id")
    private Long criterionId;

    @Column(name = "criterion_name", length = 200)
    private String criterionName;

    @Enumerated(EnumType.STRING)
    @Column(name = "topic_type", nullable = false, length = 50)
    @Builder.Default
    private DiscussionTopicType topicType = DiscussionTopicType.GENERAL;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private DiscussionTopicStatus status = DiscussionTopicStatus.OPEN;

    @Column(name = "resolution_rationale", columnDefinition = "TEXT")
    private String resolutionRationale;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "topic", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<CalibrationDiscussionComment> comments = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.topicType == null) this.topicType = DiscussionTopicType.GENERAL;
        if (this.status == null) this.status = DiscussionTopicStatus.OPEN;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
