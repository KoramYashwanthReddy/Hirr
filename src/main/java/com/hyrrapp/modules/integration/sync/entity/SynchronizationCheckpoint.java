package com.hyrrapp.modules.integration.sync.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "integration_sync_checkpoints", indexes = {
        @Index(name = "idx_sync_checkpoint_run_seq", columnList = "run_id, sequence_number")
}, uniqueConstraints = @UniqueConstraint(name = "uk_sync_checkpoint_run_seq", columnNames = {"run_id", "sequence_number"}))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SynchronizationCheckpoint {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "run_id", nullable = false) private Long runId;
    @Column(name = "operation", nullable = false, length = 64) private String operation;
    @Column(name = "sequence_number", nullable = false) private int sequenceNumber;
    @Column(name = "provider_cursor", length = 2000) private String providerCursor;
    @Column(name = "records_processed_before", nullable = false) private long recordsProcessedBefore;
    @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @PrePersist void timestamp() { if (createdAt == null) createdAt = LocalDateTime.now(); }
}
