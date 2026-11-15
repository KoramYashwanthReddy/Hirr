package com.hyrrapp.modules.support.knowledge.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_approval_requests",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ska_req_id", columnNames = {"request_id"})
        },
        indexes = {
                @Index(name = "idx_ska_req_id", columnList = "request_id"),
                @Index(name = "idx_ska_req_article", columnList = "article_id"),
                @Index(name = "idx_ska_req_state", columnList = "workflow_state")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeApprovalRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false, unique = true, length = 64)
    private String requestId;

    @Column(name = "article_id", nullable = false, length = 64)
    private String articleId;

    @Column(name = "revision_id", nullable = false, length = 64)
    private String revisionId;

    @Column(name = "revision_number", nullable = false)
    private int revisionNumber;

    @Column(name = "requesting_user_id", nullable = false, length = 128)
    private String requestingUserId;

    @Column(name = "requesting_user_name", nullable = false, length = 128)
    private String requestingUserName;

    @Column(name = "workflow_state", nullable = false, length = 32)
    @Builder.Default
    private String workflowState = "PENDING_REVIEW";

    @Column(name = "assigned_reviewer_id", length = 128)
    private String assignedReviewerId;

    @Column(name = "assigned_reviewer_name", length = 128)
    private String assignedReviewerName;

    @Column(name = "decision_timestamp")
    private LocalDateTime decisionTimestamp;

    @Column(name = "decision_maker_id", length = 128)
    private String decisionMakerId;

    @Column(name = "decision_maker_name", length = 128)
    private String decisionMakerName;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "review_comments", columnDefinition = "TEXT")
    private String reviewComments;

    @Column(name = "scope_type", nullable = false, length = 32)
    @Builder.Default
    private String scopeType = "GLOBAL";

    @Column(name = "scope_id", length = 128)
    private String scopeId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
