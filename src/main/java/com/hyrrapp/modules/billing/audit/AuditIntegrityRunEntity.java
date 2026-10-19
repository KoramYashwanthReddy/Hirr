package com.hyrrapp.modules.billing.audit;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_audit_integrity_runs", indexes = {
        @Index(name = "idx_audit_integrity_partition", columnList = "partition_key, started_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditIntegrityRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, unique = true, length = 128)
    private String runId;

    @Column(name = "partition_key", nullable = false, length = 64)
    private String partitionKey;

    @Column(name = "start_sequence", nullable = false)
    private Long startSequence;

    @Column(name = "end_sequence", nullable = false)
    private Long endSequence;

    @Column(name = "records_checked", nullable = false)
    private Long recordsChecked;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private AuditIntegrityStatus status;

    @Column(name = "mismatched_event_id", length = 100)
    private String mismatchedEventId;

    @Column(name = "mismatch_details", length = 500)
    private String mismatchDetails;

    @Column(name = "verified_by", nullable = false, length = 150)
    private String verifiedBy;

    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    public void prePersist() {
        if (startedAt == null) {
            startedAt = LocalDateTime.now();
        }
    }
}
