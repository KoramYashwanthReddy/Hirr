package com.hyrrapp.modules.jobs.bulk.document;

import com.hyrrapp.modules.jobs.bulk.enums.BulkJobBatchStatus;
import com.hyrrapp.modules.jobs.bulk.enums.BulkJobImportMode;
import com.hyrrapp.modules.jobs.bulk.enums.BulkJobOperationType;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkProgress {


    private Long id;

    @Builder.Default
    private java.util.List<BulkRowProgress> rows = new java.util.ArrayList<>();

    private String batchReference;


    private BulkJobOperationType operationType;


    @Builder.Default
    private BulkJobBatchStatus status = BulkJobBatchStatus.PENDING;


    @Builder.Default
    private BulkJobImportMode importMode = BulkJobImportMode.VALIDATE_ONLY;

    private Long companyId;

    private Long userId;

    private String actorEmail;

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

    private String summaryJson;

    private String errorMessage;

    @Builder.Default
    private Instant createdAt = Instant.now();

    @Builder.Default
    private Instant updatedAt = Instant.now();

    private Instant completedAt;

    public void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
