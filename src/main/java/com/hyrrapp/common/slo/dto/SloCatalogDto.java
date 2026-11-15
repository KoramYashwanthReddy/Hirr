package com.hyrrapp.common.slo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SloCatalogDto {
    private String system;
    private Integer phase;
    private Map<String, Object> module;
    private Map<String, Object> governance;
}

