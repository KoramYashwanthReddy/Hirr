package com.hyrrapp.modules.jobs.bulk.entity;

import com.hyrrapp.modules.jobs.bulk.enums.BulkJobBatchStatus;
import com.hyrrapp.modules.jobs.bulk.enums.BulkJobImportMode;
import com.hyrrapp.modules.jobs.bulk.enums.BulkJobOperationType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "bulk_job_batches", indexes = {
        @Index(name = "idx_bulk_job_batches_ref", columnList = "batchReference"),
        @Index(name = "idx_bulk_job_batches_company", columnList = "companyId"),
        @Index(name = "idx_bulk_job_batches_user", columnList = "userId"),
        @Index(name = "idx_bulk_job_batches_status", columnList = "status"),
        @Index(name = "idx_bulk_job_batches_created_at", columnList = "createdAt DESC")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkJobBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String batchReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private BulkJobOperationType operationType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private BulkJobBatchStatus status = BulkJobBatchStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private BulkJobImportMode importMode = BulkJobImportMode.VALIDATE_ONLY;

    private Long companyId;

    private Long userId;

    @Column(length = 255)
    private String actorEmail;

    @Column(length = 255)
    private String originalFileName;

    @Builder.Default
    private Long fileSizeBytes = 0L;

    @Builder.Default
    private int totalRows = 0;

    @Builder.Default
    private int validRows = 0;

    @Builder.Default
    private int invalidRows = 0;

    @Builder.Default
    private int duplicateRows = 0;

    @Builder.Default
    private int processedRows = 0;

    @Builder.Default
    private int successRows = 0;

    @Builder.Default
    private int failedRows = 0;

    @Builder.Default
    private int skippedRows = 0;

    @Column(columnDefinition = "TEXT")
    private String summaryJson;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    private Instant completedAt;

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
