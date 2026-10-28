package com.hyrrapp.modules.jobs.bulk.dto;

import com.hyrrapp.modules.jobs.bulk.enums.BulkJobImportMode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkJobImportRequest {
    @Builder.Default
    private BulkJobImportMode importMode = BulkJobImportMode.CREATE_DRAFT;
    private Long companyId;
    private String clientBatchId;
    private boolean skipDuplicates;
}
