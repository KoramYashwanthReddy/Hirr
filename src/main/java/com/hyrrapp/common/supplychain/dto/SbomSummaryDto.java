package com.hyrrapp.common.supplychain.dto;

import lombok.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SbomSummaryDto {
    private String sbomId;
    private String specVersion;
    private String format;
    private String serialNumber;
    private Integer componentCount;
    private String artifactSha256;
    private Instant generatedAt;
    private Map<String, Integer> licenseDistribution;
    private Map<String, Integer> scopeDistribution;
    private List<DependencyItemDto> sampleComponents;
}

