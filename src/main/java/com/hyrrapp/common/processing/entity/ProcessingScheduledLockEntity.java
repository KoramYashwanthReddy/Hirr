package com.hyrrapp.common.processing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_processing_scheduled_locks")
public class ProcessingScheduledLockEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "lock_key", nullable = false, unique = true, length = 100)
    private String lockKey;

    @Column(name = "task_name", nullable = false, length = 100)
    private String taskName;

    @Column(name = "last_execution_start")
    private Instant lastExecutionStart;

    @Column(name = "last_execution_end")
    private Instant lastExecutionEnd;

    @Column(name = "last_execution_status", nullable = false, length = 32)
    @Builder.Default
    private String lastExecutionStatus = "IDLE"; // IDLE, RUNNING, COMPLETED, FAILED

    @Column(name = "locked_by", length = 128)
    private String lockedBy;

    @Column(name = "lock_expires_at")
    private Instant lockExpiresAt;

    @Column(name = "logical_period_key", length = 64)
    private String logicalPeriodKey;

    @Column(name = "missed_executions_count", nullable = false)
    @Builder.Default
    private Integer missedExecutionsCount = 0;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

