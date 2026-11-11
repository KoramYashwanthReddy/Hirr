package com.hyrrapp.modules.integration.logs.dto;

import lombok.Builder;

import java.util.List;
import java.util.Map;

@Builder
public record ActivityFilterOptionsDto(
        List<String> categories,
        List<String> outcomes,
        List<Map<String, Object>> endpoints,
        List<Map<String, Object>> rules,
        List<Map<String, Object>> instances
) {
}
