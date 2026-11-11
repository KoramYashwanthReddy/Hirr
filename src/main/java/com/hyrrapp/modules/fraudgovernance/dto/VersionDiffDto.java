package com.hyrrapp.modules.fraudgovernance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VersionDiffDto {
    private String ruleCode;
    private Integer baseVersionNumber;
    private Integer targetVersionNumber;
    private String baseConfigJson;
    private String targetConfigJson;
    private Map<String, Object> differences;
    private String diffSummary;
}

