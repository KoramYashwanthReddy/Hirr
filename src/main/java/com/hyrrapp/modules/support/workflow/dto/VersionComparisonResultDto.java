package com.hyrrapp.modules.support.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VersionComparisonResultDto {
    private String configId;
    private int sourceVersion;
    private String sourceDescriptor;
    private String targetDescriptor; // e.g. "Version 2" or "Working Draft (Rev 3)"
    private int additionsCount;
    private int deletionsCount;
    private int modificationsCount;
    private List<FieldDifferenceDto> differences;
    private Instant comparedAt;
}

