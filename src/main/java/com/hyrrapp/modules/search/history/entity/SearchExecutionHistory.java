package com.hyrrapp.modules.search.history.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Authoritative entity for search execution history records (Module 73).
 */
@Entity
@Table(
        name = "search_execution_histories",
        indexes = {
                @Index(name = "idx_search_exec_hist_user_time", columnList = "user_id, executed_at DESC"),
                @Index(name = "idx_search_exec_hist_user_domain", columnList = "user_id, domain"),
                @Index(name = "idx_search_exec_hist_user_status", columnList = "user_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchExecutionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "execution_id", nullable = false, unique = true, length = 64)
    private String executionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Builder.Default
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId = 0L;

    @Builder.Default
    @Column(name = "domain", nullable = false, length = 50)
    private String domain = "JOB";

    @Column(name = "title", length = 255)
    private String title;

    @Column(name = "query_text", length = 500)
    private String queryText;

    @Column(name = "query_definition_json", nullable = false, columnDefinition = "TEXT")
    private String queryDefinitionJson;

    @Column(name = "filters_summary", length = 1000)
    private String filtersSummary;

    @Column(name = "sort_criteria", length = 100)
    private String sortCriteria;

    @Builder.Default
    @Column(name = "status", nullable = false, length = 50)
    private String status = "SUCCESS"; // SUCCESS, FAILED, CANCELLED

    @Builder.Default
    @Column(name = "result_count", nullable = false)
    private Integer resultCount = 0;

    @Builder.Default
    @Column(name = "duration_ms", nullable = false)
    private Long durationMs = 0L;

    @Builder.Default
    @Column(name = "source", nullable = false, length = 50)
    private String source = "DIRECT_SEARCH"; // DIRECT_SEARCH, TEMPLATE_EXECUTION, SAVED_SEARCH_EXECUTION, RE_EXECUTION

    @Builder.Default
    @Column(name = "schema_version", nullable = false)
    private Integer schemaVersion = 1;

    @Column(name = "executed_at", nullable = false)
    private LocalDateTime executedAt;

    @PrePersist
    protected void onCreate() {
        if (executedAt == null) {
            executedAt = LocalDateTime.now();
        }
        if (executionId == null) {
            executionId = "hx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
    }
}

