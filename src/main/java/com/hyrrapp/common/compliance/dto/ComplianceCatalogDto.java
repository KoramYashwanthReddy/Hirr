package com.hyrrapp.common.compliance.dto;

import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class ComplianceCatalogDto {
    private String system;
    private Integer phase;
    private Map<String, Object> module;
    private Map<String, Object> governance;
    private List<Map<String, Object>> invariants;
    private List<String> controlStatuses;
    private List<String> verificationResults;
    private List<String> gapStatuses;
    private List<String> evidenceFreshnessStates;
    private List<String> evidenceTypes;
}

