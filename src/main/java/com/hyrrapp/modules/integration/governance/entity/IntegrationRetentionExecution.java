package com.hyrrapp.modules.integration.governance.entity;

import com.hyrrapp.modules.integration.governance.model.RetentionJobStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_retention_executions",
        indexes = {
                @Index(name = "idx_ret_exec_company", columnList = "company_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationRetentionExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "policy_category", nullable = false, length = 50)
    private String policyCategory;

    @Column(name = "cutoff_date", nullable = false)
    private LocalDateTime cutoffDate;

    @Column(name = "retention_days", nullable = false)
    private Integer retentionDays;

    @Column(name = "eligible_record_count", nullable = false)
    @Builder.Default
    private Long eligibleRecordCount = 0L;

    @Column(name = "processed_record_count", nullable = false)
    @Builder.Default
    private Long processedRecordCount = 0L;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private RetentionJobStatus status;

    @Column(name = "is_dry_run", nullable = false)
    @Builder.Default
    private Boolean isDryRun = true;

    @Column(name = "executed_by", nullable = false, length = 100)
    private String executedBy;

    @Column(name = "execution_duration_ms", nullable = false)
    @Builder.Default
    private Long executionDurationMs = 0L;

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.isDryRun == null) {
            this.isDryRun = true;
        }
        if (this.eligibleRecordCount == null) {
            this.eligibleRecordCount = 0L;
        }
        if (this.processedRecordCount == null) {
            this.processedRecordCount = 0L;
        }
        if (this.executionDurationMs == null) {
            this.executionDurationMs = 0L;
        }
    }
}
