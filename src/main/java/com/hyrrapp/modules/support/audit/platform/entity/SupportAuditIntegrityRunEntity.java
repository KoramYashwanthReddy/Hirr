package com.hyrrapp.modules.support.audit.platform.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_audit_integrity_runs", indexes = {
        @Index(name = "idx_sair_run_id", columnList = "runId"),
        @Index(name = "idx_sair_partition", columnList = "partitionKey, startedAt DESC"),
        @Index(name = "idx_sair_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportAuditIntegrityRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, unique = true, length = 64)
    private String runId;

    @Column(name = "partition_key", nullable = false, length = 64)
    @Builder.Default
    private String partitionKey = "GLOBAL";

    @Column(name = "start_sequence", nullable = false)
    @Builder.Default
    private Long startSequence = 1L;

    @Column(name = "end_sequence", nullable = false)
    @Builder.Default
    private Long endSequence = 1L;

    @Column(name = "records_checked", nullable = false)
    @Builder.Default
    private Long recordsChecked = 0L;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "VERIFIED"; // VERIFIED, TAMPER_DETECTED, ERROR

    @Column(name = "mismatched_event_id", length = 64)
    private String mismatchedEventId;

    @Column(name = "mismatch_details", columnDefinition = "TEXT")
    private String mismatchDetails;

    @Column(name = "verified_by", nullable = false, length = 255)
    private String verifiedBy;

    @Column(name = "started_at", nullable = false)
    @Builder.Default
    private Instant startedAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;
}

