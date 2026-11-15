package com.hyrrapp.modules.support.events.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventCompatibilityReportDto {
    private String eventType;
    private String targetVersion;
    private boolean backwardCompatible;
    private List<String> compatibilityAssertions;
    private List<String> potentialRisks;
    private String migrationAdvice;
}

