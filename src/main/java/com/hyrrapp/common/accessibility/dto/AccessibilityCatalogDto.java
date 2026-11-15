package com.hyrrapp.common.accessibility.dto;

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
public class AccessibilityCatalogDto {
    private String system;
    private Integer phase;
    private Map<String, Object> module;
    private Map<String, Object> governance;
}

