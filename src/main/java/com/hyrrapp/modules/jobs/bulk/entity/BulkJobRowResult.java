package com.hyrrapp.modules.jobs.bulk.entity;

import com.hyrrapp.modules.jobs.bulk.enums.BulkRowStatus;
import com.hyrrapp.modules.jobs.bulk.enums.DuplicateMatchLevel;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "bulk_job_row_results", indexes = {
        @Index(name = "idx_bulk_job_rows_batch_id", columnList = "batchId"),
        @Index(name = "idx_bulk_job_rows_status", columnList = "status"),
        @Index(name = "idx_bulk_job_rows_created_job", columnList = "createdJobId")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkJobRowResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long batchId;

    @Column(nullable = false)
    private int rowNumber;

    @Column(length = 255)
    private String jobTitle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private BulkRowStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private DuplicateMatchLevel duplicateMatchLevel = DuplicateMatchLevel.NONE;

    @Column(length = 1000)
    private String duplicateReason;

    private Long createdJobId;

    @Column(columnDefinition = "TEXT")
    private String validationErrorsJson;

    @Column(columnDefinition = "TEXT")
    private String warningsJson;

    @Column(columnDefinition = "TEXT")
    private String rawDataJson;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
