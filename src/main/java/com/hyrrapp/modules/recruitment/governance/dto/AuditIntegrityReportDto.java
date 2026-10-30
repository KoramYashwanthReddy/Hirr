package com.hyrrapp.modules.recruitment.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditIntegrityReportDto {
    private Long tenantId;
    private boolean valid;
    private long totalRecordsEvaluated;
    private long brokenLinksCount;
    private List<String> corruptedEventRefs;
    private String headHash;
    private LocalDateTime evaluatedAt;
}

