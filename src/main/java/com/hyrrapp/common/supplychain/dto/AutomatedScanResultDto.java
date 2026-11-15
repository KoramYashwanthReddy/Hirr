package com.hyrrapp.common.supplychain.dto;

import lombok.*;
import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomatedScanResultDto {
    private String scanId;
    private Boolean isPassing;
    private Integer totalDependenciesScanned;
    private Integer vulnerabilitiesFound;
    private Integer criticalCount;
    private Integer highCount;
    private Integer mediumCount;
    private Integer lowCount;
    private Integer exceptionsApplied;
    private Instant scannedAt;
    private List<VulnerabilityFindingDto> findings;
    private String message;
}

