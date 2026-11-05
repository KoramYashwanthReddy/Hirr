package com.hyrrapp.search.validation;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted checkpoint representing restartable search validation progress for a domain.
 */
@Entity
@Table(
        name = "search_validation_checkpoints",
        uniqueConstraints = @UniqueConstraint(name = "uq_validation_run_domain", columnNames = {"run_id", "domain"})
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidationCheckpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, length = 64)
    private String runId;

    @Enumerated(EnumType.STRING)
    @Column(name = "domain", nullable = false, length = 50)
    private IndexFamily domain;

    @Builder.Default
    @Column(name = "last_processed_id")
    private Long lastProcessedId = 0L;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private ValidationStatus status = ValidationStatus.VALID;

    @Builder.Default
    @Column(name = "scanned_count")
    private long scannedCount = 0L;

    @Builder.Default
    @Column(name = "valid_count")
    private long validCount = 0L;

    @Builder.Default
    @Column(name = "invalid_count")
    private long invalidCount = 0L;

    @Builder.Default
    @Column(name = "unresolved_count")
    private long unresolvedCount = 0L;

    @Builder.Default
    @Column(name = "skipped_count")
    private long skippedCount = 0L;

    @Builder.Default
    @Column(name = "error_count")
    private long errorCount = 0L;

    @Builder.Default
    @Column(name = "findings_count")
    private long findingsCount = 0L;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @PrePersist
    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

