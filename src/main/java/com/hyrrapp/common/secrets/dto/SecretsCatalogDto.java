package com.hyrrapp.common.secrets.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecretsCatalogDto {
    private String system;
    private Integer phase;
    private String moduleCode;
    private String moduleName;
    private List<Map<String, Object>> invariants;
    private List<Map<String, Object>> secretCategories;
    private List<String> rotationLifecycleStates;
    private List<Map<String, Object>> complianceRules;
}

