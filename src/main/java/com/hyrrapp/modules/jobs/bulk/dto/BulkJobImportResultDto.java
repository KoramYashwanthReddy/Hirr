package com.hyrrapp.modules.jobs.bulk.dto;

import com.hyrrapp.modules.jobs.bulk.enums.BulkJobBatchStatus;
import com.hyrrapp.modules.jobs.bulk.enums.BulkJobImportMode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkJobImportResultDto {
    private String batchReference;
    private BulkJobBatchStatus status;
    private BulkJobImportMode importMode;
    private int totalRows;
    private int validRows;
    private int invalidRows;
    private int duplicateRows;
    private int createdJobsCount;
    private int failedRows;
    private int skippedRows;
    private String summary;
    private String errorMessage;
    private Instant createdAt;
    private Instant completedAt;

    @Builder.Default
    private List<BulkJobRowResultDto> rowResults = new ArrayList<>();
}
