package com.hyrrapp.common.acceptance.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_acceptance_test_campaigns")
public class SupportAcceptanceCampaignEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id", nullable = false, unique = true, length = 64)
    private String campaignId;

    @Column(name = "campaign_name", nullable = false, length = 128)
    private String campaignName;

    @Column(name = "target_dimension", nullable = false, length = 64)
    private String targetDimension;

    @Column(name = "verdict", nullable = false, length = 32)
    private String verdict;

    @Column(name = "total_tests", nullable = false)
    private Integer totalTests;

    @Column(name = "passed_tests", nullable = false)
    private Integer passedTests;

    @Column(name = "failed_tests", nullable = false)
    private Integer failedTests;

    @Column(name = "blocked_tests", nullable = false)
    private Integer blockedTests;

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at", nullable = false)
    private OffsetDateTime completedAt;

    @Column(name = "executed_by", nullable = false, length = 128)
    private String executedBy;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;
}

