package com.hyrrapp.common.supplychain.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupplyChainCatalogDto {
    private String system;
    private Integer phase;
    private String moduleCode;
    private String moduleName;
    private List<Map<String, Object>> invariants;
    private List<Map<String, Object>> ecosystems;
    private List<String> vulnerabilityLifecycleStates;
    private Map<String, Object> remediationSlaDays;
    private Map<String, Object> licensePolicy;
}

