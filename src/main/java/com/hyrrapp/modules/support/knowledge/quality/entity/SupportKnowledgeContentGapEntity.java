package com.hyrrapp.modules.support.knowledge.quality.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_content_gaps",
        indexes = {
                @Index(name = "idx_skcg_grouping_key", columnList = "grouping_key"),
                @Index(name = "idx_skcg_gap_category", columnList = "gap_category"),
                @Index(name = "idx_skcg_priority", columnList = "priority"),
                @Index(name = "idx_skcg_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeContentGapEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "gap_id", nullable = false, unique = true, length = 64)
    private String gapId;

    @Column(name = "grouping_key", nullable = false, unique = true, length = 128)
    private String groupingKey;

    @Column(name = "gap_category", nullable = false, length = 64)
    private String gapCategory; // MISSING_TOPIC, HIGH_ESCALATION, UNRESOLVED_TROUBLESHOOTING, NEGATIVE_FEEDBACK_CLUSTER

    @Column(name = "topic_title", nullable = false, length = 256)
    private String topicTitle;

    @Column(name = "context_id", length = 64)
    private String contextId;

    @Column(name = "issue_type", length = 64)
    private String issueType;

    @Column(name = "related_article_id", length = 64)
    private String relatedArticleId;

    @Column(name = "related_flow_id", length = 64)
    private String relatedFlowId;

    @Column(name = "evidence_summary", nullable = false, columnDefinition = "TEXT")
    private String evidenceSummary;

    @Column(name = "occurrence_count", nullable = false)
    @Builder.Default
    private int occurrenceCount = 1;

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "MEDIUM"; // LOW, MEDIUM, HIGH, URGENT

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "OPEN"; // OPEN, INVESTIGATING, ACTION_REQUIRED, RESOLVED, DISMISSED

    @Column(name = "assigned_owner", length = 128)
    private String assignedOwner;

    @CreationTimestamp
    @Column(name = "first_observed_at", nullable = false, updatable = false)
    private LocalDateTime firstObservedAt;

    @UpdateTimestamp
    @Column(name = "last_observed_at", nullable = false)
    private LocalDateTime lastObservedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;
}

