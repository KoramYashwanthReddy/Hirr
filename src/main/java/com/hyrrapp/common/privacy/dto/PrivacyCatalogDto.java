package com.hyrrapp.common.privacy.dto;

import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class PrivacyCatalogDto {
    private String system;
    private Integer phase;
    private Map<String, Object> module;
    private Map<String, Object> governance;
    private List<Map<String, Object>> invariants;
    private List<Map<String, Object>> dataCategories;
    private List<String> requestTypes;
    private List<String> lifecycleStates;
    private List<String> retentionAnchors;
    private List<String> retentionActions;
}

