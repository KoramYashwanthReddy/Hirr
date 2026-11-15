package com.hyrrapp.common.release.dto;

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
public class ReleaseCatalogDto {
    private String serviceName;
    private String moduleCode;
    private String moduleName;
    private String description;
    private List<Map<String, Object>> domains;
    private List<Map<String, Object>> invariants;
}

