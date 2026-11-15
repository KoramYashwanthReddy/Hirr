package com.hyrrapp.modules.support.config.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentComparisonDto {
    private String propertyKey;
    private String owningModule;
    private String category;
    private boolean secret;
    private Map<String, String> valuesByEnvironment;
    private boolean consistent;
    private String notes;
}

