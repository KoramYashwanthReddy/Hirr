package com.hyrrapp.modules.support.selfservice.portal.dto;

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
public class SelfServiceCatalogDto {
    private String system;
    private int phase;
    private Map<String, Object> module;
    private Map<String, Object> governance;
    private List<Map<String, Object>> capabilities;
}

