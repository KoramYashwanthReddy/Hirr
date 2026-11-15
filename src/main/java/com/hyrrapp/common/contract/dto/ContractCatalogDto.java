package com.hyrrapp.common.contract.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContractCatalogDto {
    private String module;
    private String phase;
    private String title;
    private String version;
    private List<Map<String, Object>> domains;
    private List<Map<String, Object>> invariants;
    private Map<String, Object> baselineStandards;
    private Map<String, Object> summary;
}

