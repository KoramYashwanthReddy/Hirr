package com.hyrrapp.modules.support.knowledge.quality.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_knowledge_quality_findings",
        indexes = {
                @Index(name = "idx_skqf_audit_id", columnList = "audit_id"),
                @Index(name = "idx_skqf_article_id", columnList = "article_id"),
                @Index(name = "idx_skqf_severity", columnList = "severity"),
                @Index(name = "idx_skqf_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportKnowledgeQualityFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_id", nullable = false, unique = true, length = 64)
    private String findingId;

    @Column(name = "audit_id", nullable = false, length = 64)
    private String auditId;

    @Column(name = "article_id", nullable = false, length = 64)
    private String articleId;

    @Column(name = "revision_number", nullable = false)
    @Builder.Default
    private int revisionNumber = 1;

    @Column(name = "finding_category", nullable = false, length = 64)
    private String findingCategory;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM"; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "evidence_reference", columnDefinition = "TEXT")
    private String evidenceReference;

    @Column(name = "recommended_action", columnDefinition = "TEXT")
    private String recommendedAction;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "OPEN"; // OPEN, IN_PROGRESS, RESOLVED, DISMISSED

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;
}

