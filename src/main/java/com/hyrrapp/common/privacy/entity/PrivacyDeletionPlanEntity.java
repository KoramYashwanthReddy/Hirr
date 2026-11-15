package com.hyrrapp.common.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_privacy_deletion_plans")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivacyDeletionPlanEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plan_id", length = 60, nullable = false, unique = true)
    private String planId;

    @Column(name = "request_id", length = 60)
    private String requestId;

    @Column(name = "target_subject_identifier", length = 150, nullable = false)
    private String targetSubjectIdentifier;

    @Column(name = "company_scope", length = 100, nullable = false)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "action_type", length = 40, nullable = false)
    @Builder.Default
    private String actionType = "HARD_DELETE"; // HARD_DELETE, ANONYMIZE

    @Column(name = "affected_tables_count", nullable = false)
    @Builder.Default
    private Integer affectedTablesCount = 0;

    @Column(name = "affected_records_count", nullable = false)
    @Builder.Default
    private Integer affectedRecordsCount = 0;

    @Column(name = "impact_summary_json", columnDefinition = "TEXT")
    private String impactSummaryJson;

    @Column(name = "has_active_hold", nullable = false)
    @Builder.Default
    private Boolean hasActiveHold = false;

    @Column(name = "status", length = 40, nullable = false)
    @Builder.Default
    private String status = "PREVIEW_GENERATED"; // PREVIEW_GENERATED, CONFIRMED, EXECUTING, COMPLETED, BLOCKED_BY_HOLD, FAILED

    @Column(name = "executed_by", length = 100)
    private String executedBy;

    @Column(name = "execution_summary", columnDefinition = "TEXT")
    private String executionSummary;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "executed_at")
    private Instant executedAt;
}

