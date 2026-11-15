package com.hyrrapp.modules.support.reply.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ai_conversation_summaries",
        indexes = {
                @Index(name = "idx_sacs_summary_id", columnList = "summary_id"),
                @Index(name = "idx_sacs_ticket_ref", columnList = "ticket_reference"),
                @Index(name = "idx_sacs_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiConversationSummaryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "summary_id", nullable = false, unique = true, length = 64)
    private String summaryId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "issue_overview", nullable = false, columnDefinition = "TEXT")
    private String issueOverview;

    @Column(name = "customer_objective", nullable = false, columnDefinition = "TEXT")
    private String customerObjective;

    @Column(name = "important_facts", columnDefinition = "TEXT")
    private String importantFacts;

    @Column(name = "attempted_actions", columnDefinition = "TEXT")
    private String attemptedActions;

    @Column(name = "current_status", nullable = false, columnDefinition = "TEXT")
    private String currentStatus;

    @Column(name = "outstanding_questions", columnDefinition = "TEXT")
    private String outstandingQuestions;

    @Column(name = "unresolved_issues", columnDefinition = "TEXT")
    private String unresolvedIssues;

    @Column(name = "suggested_next_steps", columnDefinition = "TEXT")
    private String suggestedNextSteps;

    @Column(name = "source_message_count", nullable = false)
    @Builder.Default
    private Integer sourceMessageCount = 0;

    @Column(name = "latest_source_message_id", length = 64)
    private String latestSourceMessageId;

    @Column(name = "is_stale", nullable = false)
    @Builder.Default
    private Boolean isStale = false;

    @Column(name = "created_by_user_id", nullable = false, length = 64)
    private String createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

